package com.bantting.post.service;

import static com.bantting.post.service.PostCommandService.event;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.member.dto.MemberActor;
import com.bantting.member.service.MemberCommandService;
import com.bantting.member.service.MemberQueryService;
import com.bantting.post.dto.JoinRequest;
import com.bantting.post.event.PostActivityEvent.Type;
import com.bantting.post.model.MealPost;
import com.bantting.post.model.Participation;
import com.bantting.post.model.ParticipationRole;
import com.bantting.post.model.ParticipationStatus;
import com.bantting.post.model.PaymentState;
import com.bantting.post.model.Post;
import com.bantting.post.model.PostStatus;
import com.bantting.post.model.RemovedReason;
import com.bantting.post.repository.ParticipationRepository;
import com.bantting.post.repository.PostRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 참여 → 마감 → 입금 확인 → 완료. 모든 변경은 글 행을 비관적 락으로 잡고 시작함 (BE-22):
 * 마지막 한 자리에 두 명이 동시에 참여하거나, 마감과 참여가 엇갈려도 집계와 상태가 어긋나지 않음.
 */
@Service
@RequiredArgsConstructor
public class ParticipationService {

    private final PostRepository postRepository;
    private final ParticipationRepository participationRepository;
    private final MemberQueryService memberQueryService;
    private final MemberCommandService memberCommandService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Transactional
    public void join(Long memberId, UUID publicId, JoinRequest request) {
        MemberActor actor = memberQueryService.requireCanAct(memberId);
        Post post = lock(publicId);
        Instant now = clock.instant();
        post.requireOpen(now);
        if (post.isHost(memberId)) {
            throw new BusinessException(ErrorCode.PARTICIPATION_ALREADY_JOINED);
        }
        if (!post.getSchoolId().equals(actor.schoolId()) || post.isHidden()
                || memberQueryService.isBlockedEither(memberId, post.getAuthorId())) {
            throw new BusinessException(ErrorCode.PARTICIPATION_BLOCKED);
        }
        if (post instanceof MealPost meal && meal.isSameGenderOnly() && meal.getHostGender() != actor.gender()) {
            throw new BusinessException(ErrorCode.PARTICIPATION_GENDER_MISMATCH);
        }
        PostRules.Entry entry = PostRules.normalizeEntry(post, request);
        if (post.collectsPayment()) {
            var hostStats = memberQueryService.getStats(List.of(post.getAuthorId())).get(post.getAuthorId());
            int hostCompleted = hostStats == null ? 0 : hostStats.completedCount();
            PostRules.requireWithinNewHostLimit(hostCompleted, PostRules.estimateOwed(post, entry));
        }

        Optional<Participation> existing = participationRepository.findByPostIdAndMemberId(post.getId(), memberId);
        if (existing.isPresent() && existing.get().isActive()) {
            throw new BusinessException(ErrorCode.PARTICIPATION_ALREADY_JOINED);
        }
        post.addParticipant(nz(entry.amount()), (int) nz(entry.quantity()));
        if (existing.isPresent()) {
            existing.get().rejoin(entry.amount(), entry.quantity(), entry.optionId(), now);
        } else {
            participationRepository.save(Participation.join(
                    post.getId(), memberId, ParticipationRole.MEMBER, entry.amount(), entry.quantity(), entry.optionId(), now));
        }
        events.publishEvent(event(post, Type.JOINED, memberId, List.of(post.getAuthorId()), null));
    }

    /** 모집 중에만 스스로 나갈 수 있음. 마감 후에는 방장이 내보내야 함 (입금 약속이 생긴 뒤라서). */
    @Transactional
    public void leave(Long memberId, UUID publicId) {
        Post post = lock(publicId);
        Participation p = requireActive(post, memberId);
        if (p.isHost()) {
            throw new BusinessException(ErrorCode.PARTICIPATION_HOST_CANNOT_LEAVE);
        }
        post.requireStatus(PostStatus.OPEN);
        p.leave(clock.instant());
        post.removeParticipant(p.amountOrZero(), p.quantityOrZero());
        events.publishEvent(event(post, Type.LEFT, memberId, List.of(post.getAuthorId()), null));
    }

    /** 내 몫 바꾸기 (배달 금액, 공구 수량·옵션) — 모집 중에만 */
    @Transactional
    public void changeEntry(Long memberId, UUID publicId, JoinRequest request) {
        Post post = lock(publicId);
        post.requireOpen(clock.instant());
        Participation p = requireActive(post, memberId);
        PostRules.Entry entry = PostRules.normalizeEntry(post, request);
        post.changeContribution(nz(entry.amount()) - p.amountOrZero(), (int) nz(entry.quantity()) - p.quantityOrZero());
        p.changeEntry(entry.amount(), entry.quantity(), entry.optionId());
    }

    @Transactional
    public void reconfirm(Long memberId, UUID publicId) {
        Post post = lock(publicId);
        post.requireOpen(clock.instant());
        requireActive(post, memberId).reconfirm();
    }

    /** 마감 (방장 또는 마감 시간 도달). 낼 금액을 스냅숏하고 입금 기한을 엶. */
    @Transactional
    public void close(Long memberId, UUID publicId) {
        Post post = lock(publicId);
        post.requireHost(memberId);
        closeLocked(post, memberId);
    }

    void closeLocked(Post post, @Nullable Long actorId) {
        Instant now = clock.instant();
        List<Participation> active = active(post);
        if (active.size() < 2) {
            throw new BusinessException(ErrorCode.POST_INVALID_STATE, "함께할 사람이 없어서 마감할 수 없어요. 취소해 주세요.");
        }
        // 재동의를 안 한 사람은 마감에 포함하지 않음
        for (Participation p : active.stream().filter(Participation::isReconfirmPending).toList()) {
            p.remove(RemovedReason.NO_RECONFIRM, now);
            post.removeParticipant(p.amountOrZero(), p.quantityOrZero());
        }
        List<Participation> remaining = active(post);
        post.close(now);
        if (post.collectsPayment()) {
            remaining.forEach(p -> p.snapshotOwed(PostRules.owedAtClose(post, p, remaining.size())));
        }
        events.publishEvent(event(post, Type.CLOSED, actorId, memberIds(remaining, false), post.paymentDueAt()));
    }

    @Transactional
    public void markSent(Long memberId, UUID publicId, boolean sent) {
        Post post = lock(publicId);
        post.requireStatus(PostStatus.CLOSED);
        Participation p = requireActive(post, memberId);
        if (sent) {
            p.markSent(clock.instant());
            events.publishEvent(event(post, Type.PAYMENT_SENT, memberId, List.of(post.getAuthorId()), null));
        } else {
            p.unmarkSent();
        }
    }

    @Transactional
    public void confirmPayment(Long hostId, UUID publicId, UUID memberPublicId, boolean confirmed) {
        Post post = lock(publicId);
        post.requireHost(hostId);
        post.requireStatus(PostStatus.CLOSED);
        Long targetId = memberQueryService.getIdByPublicId(memberPublicId);
        Participation p = requireActive(post, targetId);
        if (confirmed) {
            p.confirmPayment(clock.instant());
            events.publishEvent(event(post, Type.PAYMENT_CONFIRMED, hostId, List.of(targetId), null));
        } else {
            p.unconfirmPayment();
        }
    }

    /** 방장: 보냈다는 표시가 왔는데 통장에 없음 → 송금 전으로 되돌리고 본인에게 알림 */
    @Transactional
    public void rejectSent(Long hostId, UUID publicId, UUID memberPublicId) {
        Post post = lock(publicId);
        post.requireHost(hostId);
        post.requireStatus(PostStatus.CLOSED);
        Long targetId = memberQueryService.getIdByPublicId(memberPublicId);
        requireActive(post, targetId).rejectSent();
        events.publishEvent(event(post, Type.PAYMENT_NOT_RECEIVED, hostId, List.of(targetId), null));
    }

    /** 방장이 내보내기 (모집 중이거나 입금을 안 한 사람) */
    @Transactional
    public void remove(Long hostId, UUID publicId, UUID memberPublicId, RemovedReason reason) {
        Post post = lock(publicId);
        post.requireHost(hostId);
        if (post.getStatus() != PostStatus.OPEN && post.getStatus() != PostStatus.CLOSED) {
            throw new BusinessException(ErrorCode.POST_INVALID_STATE);
        }
        Long targetId = memberQueryService.getIdByPublicId(memberPublicId);
        Participation p = requireActive(post, targetId);
        if (p.isHost() || p.getPaymentState() == PaymentState.CONFIRMED) {
            throw new BusinessException(ErrorCode.POST_INVALID_STATE);
        }
        p.remove(reason, clock.instant());
        post.removeParticipant(p.amountOrZero(), p.quantityOrZero());
        events.publishEvent(event(post, Type.PARTICIPANT_REMOVED, hostId, List.of(targetId), null));
    }

    /** 완료: 돈을 모으는 반띵은 모든 입금이 확인돼야 함 (선입금 확정, TR-04). */
    @Transactional
    public void complete(Long hostId, UUID publicId) {
        Post post = lock(publicId);
        post.requireHost(hostId);
        List<Participation> active = active(post);
        if (post.collectsPayment() && active.stream().anyMatch(p -> p.getPaymentState() != PaymentState.CONFIRMED)) {
            throw new BusinessException(ErrorCode.PAYMENT_NOT_ALL_CONFIRMED);
        }
        post.complete(clock.instant());
        memberCommandService.recordCompleted(memberIds(active, true), post.getAuthorId());
        events.publishEvent(event(post, Type.COMPLETED, hostId, memberIds(active, false), null));
    }

    /** 재동의 기한이 지난 참여 → 자동 이탈 (배치) */
    @Transactional
    public void expireReconfirm(Participation p) {
        Post post = postRepository.findByIdForUpdate(p.getPostId()).orElse(null);
        if (post == null || !p.isActive() || !p.isReconfirmPending()) {
            return;
        }
        p.remove(RemovedReason.NO_RECONFIRM, clock.instant());
        post.removeParticipant(p.amountOrZero(), p.quantityOrZero());
        events.publishEvent(event(post, Type.RECONFIRM_EXPIRED, null, List.of(p.getMemberId(), post.getAuthorId()), null));
    }

    /** 모집 마감 시간이 지난 글 → 함께할 사람이 있으면 마감, 없으면 취소 (배치) */
    @Transactional
    public void handleDeadline(Long postId) {
        Post post = postRepository.findByIdForUpdate(postId).orElse(null);
        if (post == null || post.getStatus() != PostStatus.OPEN) {
            return;
        }
        if (active(post).size() >= 2) {
            closeLocked(post, null);
        } else {
            post.cancel(clock.instant());
            events.publishEvent(event(post, Type.CANCELLED, null, List.of(post.getAuthorId()), null));
        }
    }

    private List<Participation> active(Post post) {
        return participationRepository.findByPostIdAndStatusOrderByJoinedAt(post.getId(), ParticipationStatus.JOINED);
    }

    private Participation requireActive(Post post, Long memberId) {
        return participationRepository.findByPostIdAndMemberId(post.getId(), memberId)
                .filter(Participation::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.PARTICIPATION_NOT_FOUND));
    }

    private Post lock(UUID publicId) {
        return postRepository.findForUpdate(publicId).orElseThrow(() -> new BusinessException(ErrorCode.POST_NOT_FOUND));
    }

    private static List<Long> memberIds(List<Participation> ps, boolean includeHost) {
        return ps.stream().filter(p -> includeHost || !p.isHost()).map(Participation::getMemberId).toList();
    }

    private static long nz(@Nullable Number n) {
        return n == null ? 0 : n.longValue();
    }
}
