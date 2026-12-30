package com.bantting.post.dto;

import com.bantting.member.dto.MemberSummary;
import com.bantting.post.model.ParticipationRole;
import com.bantting.post.model.PaymentState;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record ParticipantResponse(
        MemberSummary member,
        ParticipationRole role,
        @Nullable Long amount,
        @Nullable Integer quantity,
        @Nullable String option,
        @Nullable Long owedAmount,
        PaymentState paymentState,
        boolean reconfirmPending,
        Instant joinedAt) {}
