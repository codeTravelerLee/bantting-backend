package com.bantting.moderation.dto;

import com.bantting.moderation.model.ReportReason;
import com.bantting.moderation.model.ReportTargetType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** @param targetId 글·회원은 공개 ID(UUID), 채팅·후기는 숫자 ID */
public record ReportRequest(
        @NotNull ReportTargetType targetType,
        @NotBlank @Size(max = 64) String targetId,
        @NotNull ReportReason reason,
        @Nullable @Size(max = 1000) String detail) {}
