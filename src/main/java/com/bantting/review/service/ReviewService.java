package com.bantting.review.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.json.JsonCodec;
import com.bantting.global.web.CursorPage;
import com.bantting.global.web.Cursors;
import com.bantting.member.dto.MemberSummary;
import com.bantting.member.service.MemberCommandService;
import com.bantting.member.service.MemberQueryService;
import com.bantting.notification.dto.Notice;
import com.bantting.notification.model.NotificationType;
import com.bantting.notification.service.NotificationService;
import com.bantting.post.model.PostStatus;
import com.bantting.post.service.PostQueryService;
import com.bantting.post.service.PostQueryService.PostAccess;
import com.bantting.review.dto.ReviewRequest;
import com.bantting.review.dto.ReviewResponse;
import com.bantting.review.dto.ReviewTargetResponse;
import com.bantting.review.model.Review;
import com.bantting.review.model.ReviewTag;
import com.bantting.review.repository.ReviewRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;

/**
 * 후기: 함께 완료한 사람끼리, 완료 후 14일 안에, 한 사람에게 한 번.
 * 방장 ↔ 참여자 모두 서로에게 쓸 수 있음.
 */
@Service
@RequiredArgsConstructor
public class ReviewService {

    static final Duration WINDOW = Duration.ofDays(14);

    private final ReviewRepository repository;
    private final PostQueryService postQueryService;
    private final MemberQueryService memberQueryService;
    private final MemberCommandService memberCommandService;
    private final NotificationService notificationService;
    private final JsonCodec json;
    private final Clock clock;

    @Transactional
    public void write(Long reviewerId, UUID postPublicId, ReviewRequest request) {
        memberQueryService.requireCanAct(reviewerId);
        PostAccess post = postQueryService.access(postPublicId, reviewerId);
        Long revieweeId = memberQueryService.getIdByPublicId(request.revieweeId());
        if (post.status() != PostStatus.DONE || post.doneAt() == null
                || post.doneAt().plus(WINDOW).isBefore(clock.instant())
                || reviewerId.equals(revieweeId)
                || !post.participantIds().contains(reviewerId) || !post.participantIds().contains(revieweeId)) {
            throw new BusinessException(ErrorCode.REVIEW_NOT_ALLOWED);
        }
        if (repository.existsByPostIdAndReviewerIdAndRevieweeId(post.postId(), reviewerId, revieweeId)) {
            throw new BusinessException(ErrorCode.REVIEW_DUPLICATED);
        }
        String tags = request.tags() == null || request.tags().isEmpty() ? null : json.write(request.tags());
        try {
            repository.saveAndFlush(Review.write(post.postId(), reviewerId, revieweeId, request.rating(),
                    request.comment() == null ? null : request.comment().strip(), tags));
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.REVIEW_DUPLICATED);
        }
        memberCommandService.recordReview(revieweeId, request.rating());
        notificationService.notify(new Notice(NotificationType.REVIEW_RECEIVED, List.of(revieweeId),
                "‘" + post.title() + "’에서 새 후기를 받았어요.", "/members/" + request.revieweeId()));
    }

    /** 완료된 반띵에서 후기를 쓸 수 있는 상대 목록 */
    @Transactional(readOnly = true)
    public List<ReviewTargetResponse> targets(Long reviewerId, UUID postPublicId) {
        PostAccess post = postQueryService.access(postPublicId, reviewerId);
        if (post.status() != PostStatus.DONE || !post.participantIds().contains(reviewerId)) {
            return List.of();
        }
        Set<Long> written = repository.findByPostIdAndReviewerId(post.postId(), reviewerId).stream()
                .map(Review::getRevieweeId).collect(java.util.stream.Collectors.toSet());
        List<Long> others = post.participantIds().stream().filter(id -> !id.equals(reviewerId)).toList();
        Map<Long, MemberSummary> members = memberQueryService.getSummaries(others);
        return others.stream().map(id -> new ReviewTargetResponse(members.get(id), written.contains(id))).toList();
    }

    @Transactional(readOnly = true)
    public CursorPage<ReviewResponse> received(UUID memberPublicId, @Nullable String cursor, int size) {
        Long memberId = memberQueryService.getIdByPublicId(memberPublicId);
        long before = Cursors.decodeLongs(cursor, 1, Long.MAX_VALUE)[0];
        List<Review> reviews = repository.findReceived(memberId, before, Limit.of(size + 1));
        Map<Long, MemberSummary> reviewers = memberQueryService.getSummaries(reviews.stream().map(Review::getReviewerId).toList());
        return CursorPage.of(reviews, size, r -> new ReviewResponse(r.getId(), reviewers.get(r.getReviewerId()), r.getRating(),
                r.getComment(), r.getTags() == null ? List.of() : json.read(r.getTags(), new TypeReference<List<ReviewTag>>() {}),
                r.getReply(), r.getCreatedAt()), r -> Cursors.encode(r.getId()));
    }

    /** 받은 사람이 한 번 답글 */
    @Transactional
    public void reply(Long memberId, Long reviewId, String reply) {
        Review review = repository.findById(reviewId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!review.getRevieweeId().equals(memberId) || review.getReply() != null) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        review.reply(reply.strip(), clock.instant());
    }

    /** 신고 처리용 */
    @Transactional
    public void hide(Long reviewId) {
        repository.findById(reviewId).ifPresent(r -> r.hide(clock.instant()));
    }

    @Transactional(readOnly = true)
    public @Nullable Map<String, Object> snapshot(Long reviewId) {
        return repository.findById(reviewId).map(r -> Map.<String, Object>of(
                "reviewerId", r.getReviewerId(), "revieweeId", r.getRevieweeId(), "rating", r.getRating(),
                "comment", r.getComment() == null ? "" : r.getComment())).orElse(null);
    }

    @Transactional(readOnly = true)
    public @Nullable Long authorOf(Long reviewId) {
        return repository.findById(reviewId).map(Review::getReviewerId).orElse(null);
    }
}
