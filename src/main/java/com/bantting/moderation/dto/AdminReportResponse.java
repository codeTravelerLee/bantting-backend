package com.bantting.moderation.dto;

import com.bantting.member.dto.MemberSummary;
import com.bantting.moderation.model.ReportReason;
import com.bantting.moderation.model.ReportStatus;
import com.bantting.moderation.model.ReportTargetType;
import java.time.Instant;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public record AdminReportResponse(
        Long id, MemberSummary reporter, ReportTargetType targetType, Long targetId, @Nullable MemberSummary targetMember,
        ReportReason reason, @Nullable String detail, Map<String, Object> snapshot, ReportStatus status, long sameTargetOpenCount,
        Instant createdAt) {}
