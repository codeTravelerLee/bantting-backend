package com.bantting.moderation.dto;

import com.bantting.moderation.model.Sanction;
import com.bantting.moderation.model.SanctionType;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record SanctionResponse(
        Long id, SanctionType type, String reason, Instant startsAt, @Nullable Instant endsAt, @Nullable Instant revokedAt) {

    public static SanctionResponse from(Sanction s) {
        return new SanctionResponse(s.getId(), s.getType(), s.getReason(), s.getStartsAt(), s.getEndsAt(), s.getRevokedAt());
    }
}
