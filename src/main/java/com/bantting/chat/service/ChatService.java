package com.bantting.chat.service;

import com.bantting.chat.dto.ChatMessageResponse;
import com.bantting.chat.dto.ChatRoomResponse;
import com.bantting.chat.dto.ChatRoomStateResponse;
import com.bantting.chat.model.ChatMessage;
import com.bantting.chat.model.ChatReadCursor;
import com.bantting.chat.repository.ChatMessageRepository;
import com.bantting.chat.repository.ChatReadCursorRepository;
import com.bantting.global.config.AfterCommit;
import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.realtime.RealtimePublisher;
import com.bantting.global.web.CursorPage;
import com.bantting.global.web.Cursors;
import com.bantting.member.dto.MemberSummary;
import com.bantting.member.service.MemberQueryService;
import com.bantting.post.service.PostQueryService;
import com.bantting.post.service.PostQueryService.PostAccess;
import java.time.Clock;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 채팅 (NT-01): 저장은 DB, 전달은 STOMP. 여러 파드에 나뉘어 붙은 사람들에게 Redis pub/sub으로 퍼뜨림.
 * 토픽: /topic/posts/{postPublicId}
 */
@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatMessageRepository messageRepository;
    private final ChatReadCursorRepository cursorRepository;
    private final PostQueryService postQueryService;
    private final MemberQueryService memberQueryService;
    private final RealtimePublisher realtime;
    private final Clock clock;

    public static String topic(UUID postPublicId) {
        return "/topic/posts/" + postPublicId;
    }

    @Transactional
    public ChatMessageResponse send(Long memberId, UUID postPublicId, String content, @Nullable String clientMessageId) {
        memberQueryService.requireCanAct(memberId);
        PostAccess access = requireParticipant(postPublicId, memberId);
        if (clientMessageId != null) {
            var existing = messageRepository.findByPostIdAndSenderIdAndClientMessageId(access.postId(), memberId, clientMessageId);
            if (existing.isPresent()) {
                return toResponse(existing.get(), Map.of(memberId, memberQueryService.getSummaries(List.of(memberId)).get(memberId)));
            }
        }
        ChatMessage saved;
        try {
            saved = messageRepository.saveAndFlush(ChatMessage.text(access.postId(), memberId, content.strip(), clientMessageId, clock.instant()));
        } catch (DataIntegrityViolationException e) {
            // 같은 clientMessageId가 동시에 두 번 → 먼저 저장된 것을 씀 (멱등)
            saved = messageRepository.findByPostIdAndSenderIdAndClientMessageId(access.postId(), memberId, clientMessageId)
                    .orElseThrow(() -> e);
        }
        ChatMessageResponse response = toResponse(saved, memberQueryService.getSummaries(List.of(memberId)));
        AfterCommit.run(() -> realtime.toTopic(topic(postPublicId), response));
        return response;
    }

    @Transactional
    public void system(Long postId, UUID postPublicId, String content) {
        ChatMessage saved = messageRepository.save(ChatMessage.system(postId, content, clock.instant()));
        ChatMessageResponse response = toResponse(saved, Map.of());
        AfterCommit.run(() -> realtime.toTopic(topic(postPublicId), response));
    }

    @Transactional(readOnly = true)
    public CursorPage<ChatMessageResponse> history(Long memberId, UUID postPublicId, @Nullable String cursor, int size) {
        PostAccess access = requireParticipant(postPublicId, memberId);
        long before = Cursors.decodeLongs(cursor, 1, Long.MAX_VALUE)[0];
        List<ChatMessage> messages = messageRepository.findPage(access.postId(), before, Limit.of(size + 1));
        Map<Long, MemberSummary> senders = memberQueryService.getSummaries(
                messages.stream().map(ChatMessage::getSenderId).filter(Objects::nonNull).toList());
        return CursorPage.of(messages, size, m -> toResponse(m, senders), m -> Cursors.encode(m.getId()));
    }

    @Transactional
    public void markRead(Long memberId, UUID postPublicId, Long lastReadMessageId) {
        PostAccess access = requireParticipant(postPublicId, memberId);
        var key = new ChatReadCursor.Key(access.postId(), memberId);
        cursorRepository.findById(key).ifPresentOrElse(
                c -> c.advance(lastReadMessageId, clock.instant()),
                () -> cursorRepository.save(ChatReadCursor.of(access.postId(), memberId, lastReadMessageId, clock.instant())));
    }

    @Transactional(readOnly = true)
    public ChatRoomStateResponse state(Long memberId, UUID postPublicId) {
        PostAccess access = requireParticipant(postPublicId, memberId);
        long last = cursorRepository.findById(new ChatReadCursor.Key(access.postId(), memberId))
                .map(ChatReadCursor::getLastReadMessageId).orElse(0L);
        return new ChatRoomStateResponse(messageRepository.countByPostIdAndIdGreaterThanAndDeletedAtIsNull(access.postId(), last), last);
    }

    /** 채팅 탭: 내 방들을 마지막 대화 순으로. 방이 많아도 쿼리 수는 고정 (글·작성자·마지막 메시지·안 읽은 수·보낸 사람) */
    @Transactional(readOnly = true)
    public List<ChatRoomResponse> rooms(Long memberId) {
        List<PostQueryService.ChatRoomPost> posts = postQueryService.chatRooms(memberId);
        if (posts.isEmpty()) {
            return List.of();
        }
        List<Long> postIds = posts.stream().map(PostQueryService.ChatRoomPost::postId).toList();
        Map<Long, ChatMessage> latest = messageRepository.findLatestIn(postIds).stream()
                .collect(Collectors.toMap(ChatMessage::getPostId, Function.identity()));
        Map<Long, Long> unread = new HashMap<>();
        for (Object[] row : messageRepository.countUnreadIn(postIds, memberId)) {
            unread.put((Long) row[0], (Long) row[1]);
        }
        Map<Long, MemberSummary> senders = memberQueryService.getSummaries(
                latest.values().stream().map(ChatMessage::getSenderId).filter(Objects::nonNull).distinct().toList());

        return posts.stream()
                .map(p -> {
                    ChatMessage last = latest.get(p.postId());
                    return new ChatRoomResponse(p.summary(), last == null ? null : toResponse(last, senders),
                            unread.getOrDefault(p.postId(), 0L));
                })
                .sorted(Comparator.comparing(
                        (ChatRoomResponse r) -> r.lastMessage() == null ? r.post().createdAt() : r.lastMessage().createdAt())
                        .reversed())
                .toList();
    }

    /** 신고용: 메시지 내용과 보낸 사람. 신고자가 그 채팅방 참여자일 때만. */
    @Transactional(readOnly = true)
    public @Nullable Map<String, Object> snapshotForReport(Long reporterId, Long messageId) {
        ChatMessage m = messageRepository.findById(messageId).orElse(null);
        if (m == null || m.getSenderId() == null) {
            return null;
        }
        return Map.of("postId", m.getPostId(), "senderId", m.getSenderId(), "content", m.getContent(),
                "reporterId", reporterId);
    }

    @Transactional(readOnly = true)
    public @Nullable Long senderOf(Long messageId) {
        return messageRepository.findById(messageId).map(ChatMessage::getSenderId).orElse(null);
    }

    @Transactional
    public void hideMessage(Long messageId) {
        messageRepository.findById(messageId).ifPresent(m -> m.hide(clock.instant()));
    }

    /** 구독 권한 확인 (STOMP SUBSCRIBE 때) */
    @Transactional(readOnly = true)
    public boolean canSubscribe(Long memberId, UUID postPublicId) {
        try {
            return postQueryService.access(postPublicId, memberId).participating();
        } catch (BusinessException e) {
            return false;
        }
    }

    private PostAccess requireParticipant(UUID postPublicId, Long memberId) {
        PostAccess access = postQueryService.access(postPublicId, memberId);
        if (!access.participating()) {
            throw new BusinessException(ErrorCode.CHAT_FORBIDDEN);
        }
        return access;
    }

    private static ChatMessageResponse toResponse(ChatMessage m, Map<Long, MemberSummary> senders) {
        return new ChatMessageResponse(m.getId(), m.getType(), m.getSenderId() == null ? null : senders.get(m.getSenderId()),
                m.getContent(), m.getClientMessageId(), m.getCreatedAt());
    }
}
