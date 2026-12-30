package com.bantting.post.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.json.JsonCodec;
import com.bantting.global.web.CursorPage;
import com.bantting.global.web.Cursors;
import com.bantting.member.dto.MemberActor;
import com.bantting.member.dto.MemberStatsView;
import com.bantting.member.dto.MemberSummary;
import com.bantting.member.dto.PaymentMethodResponse;
import com.bantting.member.service.MemberQueryService;
import com.bantting.post.dto.ImageResponse;
import com.bantting.post.dto.ParticipantResponse;
import com.bantting.post.dto.PostDetailResponse;
import com.bantting.post.dto.PostSummaryResponse;
import com.bantting.post.dto.RevisionResponse;
import com.bantting.post.model.GroupbuyOption;
import com.bantting.post.model.GroupbuyPost;
import com.bantting.post.model.Participation;
import com.bantting.post.model.ParticipationRole;
import com.bantting.post.model.ParticipationStatus;
import com.bantting.post.model.Post;
import com.bantting.post.model.PostCategory;
import com.bantting.post.model.PostStatus;
import com.bantting.post.repository.ParticipationRepository;
import com.bantting.post.repository.PostRepository;
import com.bantting.post.repository.PostRevisionRepository;
import com.bantting.school.service.SchoolService;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostQueryService {

    public enum Sort {
        DEADLINE,
        LATEST
    }

    public enum Mine {
        HOSTED,
        JOINED
    }

    static final int MAP_LIMIT = 300;

    private final PostRepository postRepository;
    private final ParticipationRepository participationRepository;
    private final PostRevisionRepository revisionRepository;
    private final MemberQueryService memberQueryService;
    private final SchoolService schoolService;
    private final PostImageService imageService;
    private final JsonCodec json;
    private final Clock clock;

    /** 피드 (BE-12 커서). 캠퍼스를 안 주면 내 캠퍼스. 차단 관계인 사람의 글은 뺌. */
    public CursorPage<PostSummaryResponse> feed(
            Long viewerId, @Nullable String campusCode, @Nullable PostCategory category, Sort sort,
            @Nullable String cursor, int size) {
        MemberActor viewer = memberQueryService.requireCanActOrRead(viewerId);
        Long campusId = campusCode == null ? viewer.campusId() : schoolService.getCampusId(viewer.schoolId(), campusCode);
        Set<Long> excluded = excludedAuthors(viewerId);
        Instant now = clock.instant();
        Limit limit = Limit.of(size + 1);
        List<Post> posts;
        if (sort == Sort.LATEST) {
            long cursorId = Cursors.decodeLongs(cursor, 1, Long.MAX_VALUE)[0];
            posts = postRepository.findFeedLatest(campusId, category, excluded, now, cursorId, limit);
            return page(posts, size, p -> Cursors.encode(p.getId()));
        }
        long[] c = Cursors.decodeLongs(cursor, 2, Instant.EPOCH.toEpochMilli(), 0L);
        posts = postRepository.findFeedByDeadline(campusId, category, excluded, now, Instant.ofEpochMilli(c[0]), c[1], limit);
        return page(posts, size, p -> Cursors.encode(p.getDeadlineAt().toEpochMilli(), p.getId()));
    }

    public CursorPage<PostSummaryResponse> search(Long viewerId, String query, @Nullable String cursor, int size) {
        MemberActor viewer = memberQueryService.requireCanActOrRead(viewerId);
        String q = query.strip();
        if (q.length() < 2) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "검색어는 두 글자 이상이에요.");
        }
        long cursorId = Cursors.decodeLongs(cursor, 1, Long.MAX_VALUE)[0];
        String sanitized = toFulltextTerms(q);
        if (sanitized.isEmpty()) {
            return new CursorPage<>(List.of(), null);
        }
        List<Long> ids = postRepository.searchIds(sanitized, viewer.schoolId(), clock.instant(), cursorId, size + 1);
        Set<Long> excluded = excludedAuthors(viewerId);
        Map<Long, Post> byId = postRepository.findByIdIn(ids).stream().collect(Collectors.toMap(Post::getId, Function.identity()));
        List<Post> posts = ids.stream().map(byId::get).filter(p -> p != null && !excluded.contains(p.getAuthorId())).toList();
        return page(posts, size, p -> Cursors.encode(p.getId()));
    }

    public List<PostSummaryResponse> inBounds(
            Long viewerId, @Nullable String campusCode, BigDecimal south, BigDecimal north, BigDecimal west, BigDecimal east) {
        MemberActor viewer = memberQueryService.requireCanActOrRead(viewerId);
        Long campusId = campusCode == null ? viewer.campusId() : schoolService.getCampusId(viewer.schoolId(), campusCode);
        List<Post> posts = postRepository.findInBounds(
                campusId, south, north, west, east, excludedAuthors(viewerId), clock.instant(), Limit.of(MAP_LIMIT));
        return summaries(posts);
    }

    public CursorPage<PostSummaryResponse> mine(Long viewerId, Mine which, @Nullable String cursor, int size) {
        long cursorId = Cursors.decodeLongs(cursor, 1, Long.MAX_VALUE)[0];
        ParticipationRole role = which == Mine.HOSTED ? ParticipationRole.HOST : ParticipationRole.MEMBER;
        List<Long> ids = participationRepository.findMyPostIds(viewerId, role, cursorId, Limit.of(size + 1));
        Map<Long, Post> byId = postRepository.findByIdIn(ids).stream().collect(Collectors.toMap(Post::getId, Function.identity()));
        List<Post> posts = ids.stream().map(byId::get).filter(p -> p != null).toList();
        return page(posts, size, p -> Cursors.encode(p.getId()));
    }

    public PostDetailResponse detail(Long viewerId, UUID publicId) {
        Post post = postRepository.findByPublicId(publicId).orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
        MemberActor viewer = memberQueryService.requireCanActOrRead(viewerId);
        List<Participation> active =
                participationRepository.findByPostIdAndStatusOrderByJoinedAt(post.getId(), ParticipationStatus.JOINED);
        Participation mine = active.stream().filter(p -> p.getMemberId().equals(viewerId)).findFirst().orElse(null);

        // 다른 학교 글, 차단 관계, 숨김 글(참여자 제외)은 없는 글처럼
        boolean blocked = memberQueryService.isBlockedEither(viewerId, post.getAuthorId());
        if (!post.getSchoolId().equals(viewer.schoolId()) || (mine == null && (blocked || post.isHidden()))) {
            throw new BusinessException(ErrorCode.POST_NOT_FOUND);
        }

        Set<Long> memberIds = active.stream().map(Participation::getMemberId).collect(Collectors.toCollection(HashSet::new));
        memberIds.add(post.getAuthorId());
        Map<Long, MemberSummary> members = memberQueryService.getSummaries(memberIds);
        Map<Long, String> optionLabels = post instanceof GroupbuyPost g
                ? g.getOptions().stream().collect(Collectors.toMap(GroupbuyOption::getId, GroupbuyOption::getLabel))
                : Map.of();
        List<ParticipantResponse> participants = active.stream()
                .sorted(Comparator.comparing((Participation p) -> !p.isHost()).thenComparing(Participation::getJoinedAt))
                .map(p -> toParticipant(p, members.get(p.getMemberId()), optionLabels))
                .toList();
        ParticipantResponse me = mine == null ? null : toParticipant(mine, members.get(viewerId), optionLabels);

        // 송금 수단은 마감 후 참여자에게만 보임. 모집 중에 노출하면 "먼저 보내 주세요" 사기에 쓰임.
        List<PaymentMethodResponse> methods = mine != null && post.getStatus() == PostStatus.CLOSED && post.collectsPayment()
                ? memberQueryService.getPaymentMethods(post.getAuthorId())
                : List.of();
        MemberStatsView hostStats = memberQueryService.getStats(List.of(post.getAuthorId()))
                .getOrDefault(post.getAuthorId(), new MemberStatsView(0, 0, 0, null));
        RevisionResponse revision = mine != null && mine.isReconfirmPending()
                ? revisionRepository.findFirstByPostIdOrderByIdDesc(post.getId())
                        .map(r -> new RevisionResponse(
                                json.read(r.getChangedFields(), new TypeReference<List<RevisionResponse.FieldChange>>() {}),
                                r.getRespondUntil()))
                        .orElse(null)
                : null;

        List<ImageResponse> images = imageService.images(post.getId());
        return new PostDetailResponse(
                PostSummaryResponse.of(post, members.get(post.getAuthorId()), images.isEmpty() ? null : images.getFirst()),
                post.getBody(), images, post.paymentDueAt(),
                post.isHidden(), participants, me, methods, hostStats, revision);
    }

    /**
     * 검색어는 SQL로는 바인딩 파라미터라 인젝션이 안 됨. 다만 MATCH ... IN BOOLEAN MODE가 값 안의
     * 연산자(+ - &lt; &gt; ( ) ~ * " @)를 검색 문법으로 해석하므로 지워서 "글자 그대로 찾기"만 되게 함.
     */
    static String toFulltextTerms(String query) {
        return query.replaceAll("[+\\-<>()~*\"@]", " ").replaceAll("\\s+", " ").strip();
    }

    // ---- 다른 기능용 ----

    static final java.time.Duration CHAT_KEEP_AFTER_DONE = java.time.Duration.ofDays(7);
    static final int CHAT_ROOM_LIMIT = 100;

    /** 채팅 탭에 보여줄 내 방들 (글 내부 ID와 카드 정보) */
    public List<ChatRoomPost> chatRooms(Long memberId) {
        List<Long> ids = participationRepository.findChatPostIds(
                memberId, clock.instant().minus(CHAT_KEEP_AFTER_DONE), Limit.of(CHAT_ROOM_LIMIT));
        Map<Long, Post> byId = postRepository.findByIdIn(ids).stream().collect(Collectors.toMap(Post::getId, Function.identity()));
        List<Post> posts = ids.stream().map(byId::get).filter(Objects::nonNull).toList();
        List<PostSummaryResponse> cards = summaries(posts);
        List<ChatRoomPost> result = new ArrayList<>(posts.size());
        for (int i = 0; i < posts.size(); i++) {
            result.add(new ChatRoomPost(posts.get(i).getId(), cards.get(i)));
        }
        return result;
    }

    public record ChatRoomPost(Long postId, PostSummaryResponse summary) {}

    /** 채팅·후기·신고가 "이 사람이 이 글에 참여 중인가"를 물을 때 */
    public PostAccess access(UUID publicId, Long memberId) {
        Post post = postRepository.findByPublicId(publicId).orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
        boolean member = participationRepository.findByPostIdAndMemberId(post.getId(), memberId)
                .filter(Participation::isActive).isPresent();
        List<Long> participantIds = participationRepository
                .findByPostIdAndStatusOrderByJoinedAt(post.getId(), ParticipationStatus.JOINED).stream()
                .map(Participation::getMemberId).toList();
        return new PostAccess(post.getId(), post.getPublicId(), post.getTitle(), post.getAuthorId(), post.getStatus(),
                member, participantIds, post.getDoneAt());
    }

    /** 신고 시점의 내용 보존 (작성자가 나중에 고쳐도 증거가 남게) */
    public java.util.Map<String, Object> snapshot(Long postId) {
        Post post = postRepository.findById(postId).orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
        return java.util.Map.of("title", post.getTitle(), "body", post.getBody(), "authorId", post.getAuthorId(),
                "category", post.getCategory().name());
    }

    public record PostAccess(
            Long postId, UUID publicId, String title, Long hostId, PostStatus status, boolean participating,
            List<Long> participantIds, @Nullable Instant doneAt) {}

    private CursorPage<PostSummaryResponse> page(List<Post> posts, int size, Function<Post, String> cursorOf) {
        boolean hasNext = posts.size() > size;
        List<Post> pageItems = hasNext ? posts.subList(0, size) : posts;
        return new CursorPage<>(summaries(pageItems), hasNext ? cursorOf.apply(pageItems.get(size - 1)) : null);
    }

    private List<PostSummaryResponse> summaries(List<Post> posts) {
        Map<Long, MemberSummary> authors = memberQueryService.getSummaries(posts.stream().map(Post::getAuthorId).toList());
        Map<Long, ImageResponse> thumbnails = imageService.thumbnails(posts.stream().map(Post::getId).toList());
        List<PostSummaryResponse> result = new ArrayList<>(posts.size());
        for (Post p : posts) {
            result.add(PostSummaryResponse.of(p, authors.get(p.getAuthorId()), thumbnails.get(p.getId())));
        }
        return result;
    }

    private Set<Long> excludedAuthors(Long viewerId) {
        Set<Long> ids = memberQueryService.getBlockedRelatedIds(viewerId);
        ids.add(-1L); // NOT IN ()은 문법 오류라서 자리표시자
        return ids;
    }

    private static ParticipantResponse toParticipant(Participation p, MemberSummary member, Map<Long, String> options) {
        return new ParticipantResponse(member, p.getRole(), p.getAmount(), p.getQuantity(),
                p.getGroupbuyOptionId() == null ? null : options.get(p.getGroupbuyOptionId()),
                p.getOwedAmount(), p.getPaymentState(), p.isReconfirmPending(), p.getJoinedAt());
    }
}
