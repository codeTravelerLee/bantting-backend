package com.bantting.moderation.dto;

import com.bantting.moderation.model.SanctionType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * @param accept true면 신고 인정(RESOLVED), false면 기각(REJECTED)
 * @param hideTarget 대상 글·채팅·후기를 숨김
 * @param sanction 대상 회원 제재. sanctionType이 없으면 단계에 따라 자동
 */
public record ResolveReportRequest(
        @NotNull Boolean accept, boolean hideTarget, boolean sanction, @Nullable SanctionType sanctionType,
        @Nullable @Size(max = 1000) String note) {}
