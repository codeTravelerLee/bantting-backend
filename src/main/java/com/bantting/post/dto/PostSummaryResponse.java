package com.bantting.post.dto;

import com.bantting.member.dto.MemberSummary;
import com.bantting.post.model.Post;
import com.bantting.post.model.PostCategory;
import com.bantting.post.model.PostStatus;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** 피드 카드·지도 마커 한 개. thumbnail은 첫 번째 사진 (없으면 null). */
public record PostSummaryResponse(
        UUID id,
        PostCategory category,
        PostStatus status,
        String title,
        PlaceResponse place,
        MemberSummary author,
        Instant createdAt,
        Instant deadlineAt,
        int participantCount,
        @Nullable Integer capacity,
        long currentAmount,
        int currentQuantity,
        PostDetailsResponse details,
        @Nullable ImageResponse thumbnail) {

    public static PostSummaryResponse of(Post post, MemberSummary author, @Nullable ImageResponse thumbnail) {
        return new PostSummaryResponse(
                post.getPublicId(), post.getCategory(), post.getStatus(), post.getTitle(), PlaceResponse.from(post.getPlace()),
                author, post.getCreatedAt(), post.getDeadlineAt(), post.getParticipantCount(), post.capacity(),
                post.getCurrentAmount(), post.getCurrentQuantity(), PostDetailsResponse.from(post), thumbnail);
    }
}
