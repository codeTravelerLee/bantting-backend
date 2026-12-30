package com.bantting.post.service;

import static com.bantting.post.service.PostCommandService.event;

import com.bantting.post.event.PostActivityEvent.Type;
import com.bantting.post.model.Participation;
import com.bantting.post.model.ParticipationStatus;
import com.bantting.post.model.PaymentState;
import com.bantting.post.model.Post;
import com.bantting.post.repository.ParticipationRepository;
import com.bantting.post.repository.PostRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 시간이 되면 저절로 일어나는 일. 파드가 여러 개여도 ShedLock으로 한 곳에서만 돎 (BE-23).
 * 글 하나씩 별도 트랜잭션 — 하나가 실패해도 나머지는 처리됨.
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "bantting.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class PostScheduler {

    private static final Logger log = LoggerFactory.getLogger(PostScheduler.class);
    static final Duration TICK = Duration.ofMinutes(1);

    private final PostRepository postRepository;
    private final ParticipationRepository participationRepository;
    private final ParticipationService participationService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT30S")
    @SchedulerLock(name = "post.deadline", lockAtMostFor = "PT5M")
    public void closeExpired() {
        for (Post post : postRepository.findExpiredOpen(clock.instant(), Limit.of(200))) {
            try {
                participationService.handleDeadline(post.getId());
            } catch (RuntimeException e) {
                log.warn("Deadline handling failed: post={}", post.getId(), e);
            }
        }
    }

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT40S")
    @SchedulerLock(name = "post.reconfirm", lockAtMostFor = "PT5M")
    public void expireReconfirm() {
        for (Participation p : participationRepository.findByReconfirmDueAtBefore(clock.instant(), Limit.of(200))) {
            try {
                participationService.expireReconfirm(p);
            } catch (RuntimeException e) {
                log.warn("Reconfirm expiry failed: participation={}", p.getId(), e);
            }
        }
    }

    /** 입금 기한이 막 지난 글: 방장과 미입금자에게 한 번 알림 (지난 1분 사이에 기한이 된 것만). */
    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT50S")
    @SchedulerLock(name = "post.paymentOverdue", lockAtMostFor = "PT5M")
    @Transactional(readOnly = true)
    public void notifyPaymentOverdue() {
        Instant now = clock.instant();
        Instant windowStart = now.minus(TICK);
        for (Post post : postRepository.findCollectingSince(now.minus(Duration.ofDays(8)))) {
            Instant due = post.paymentDueAt();
            if (due == null || due.isAfter(now) || !due.isAfter(windowStart)) {
                continue;
            }
            List<Long> unpaid = participationRepository
                    .findByPostIdAndStatusOrderByJoinedAt(post.getId(), ParticipationStatus.JOINED).stream()
                    .filter(p -> !p.isHost() && p.getPaymentState() != PaymentState.CONFIRMED)
                    .map(Participation::getMemberId)
                    .toList();
            if (!unpaid.isEmpty()) {
                List<Long> recipients = new java.util.ArrayList<>(unpaid);
                recipients.add(post.getAuthorId());
                events.publishEvent(event(post, Type.PAYMENT_OVERDUE, null, recipients, due));
            }
        }
    }
}
