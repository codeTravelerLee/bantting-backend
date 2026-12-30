package com.bantting.post.dto;

import com.bantting.member.dto.MemberStatsView;
import com.bantting.member.dto.PaymentMethodResponse;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 글 상세.
 *
 * @param images 사진, 보여줄 순서대로
 * @param me 내가 참여 중이면 내 참여 (없으면 null)
 * @param hostPaymentMethods 방장 송금 수단. 마감 후, 참여자에게만 (TR-05)
 * @param hostStats 방장 신뢰 지표
 * @param latestRevision 내가 재동의해야 하는 변경 (없으면 null)
 */
public record PostDetailResponse(
        PostSummaryResponse post,
        String body,
        List<ImageResponse> images,
        @Nullable Instant paymentDueAt,
        boolean hidden,
        List<ParticipantResponse> participants,
        @Nullable ParticipantResponse me,
        List<PaymentMethodResponse> hostPaymentMethods,
        MemberStatsView hostStats,
        @Nullable RevisionResponse latestRevision) {}
