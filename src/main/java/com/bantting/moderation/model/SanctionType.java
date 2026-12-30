package com.bantting.moderation.model;

import java.time.Duration;
import org.jspecify.annotations.Nullable;

/** 단계적 제재 (TR-07): 경고 → 7일 → 30일 → 영구 */
public enum SanctionType {
    WARNING(Duration.ZERO),
    SUSPENSION_7D(Duration.ofDays(7)),
    SUSPENSION_30D(Duration.ofDays(30)),
    BAN(null);

    private final @Nullable Duration duration;

    SanctionType(@Nullable Duration duration) {
        this.duration = duration;
    }

    public @Nullable Duration duration() {
        return duration;
    }

    /** 이전 유효 제재 수로 다음 단계를 정함 */
    public static SanctionType next(long previousCount) {
        return switch ((int) Math.min(previousCount, 3)) {
            case 0 -> WARNING;
            case 1 -> SUSPENSION_7D;
            case 2 -> SUSPENSION_30D;
            default -> BAN;
        };
    }

    public String label() {
        return switch (this) {
            case WARNING -> "경고";
            case SUSPENSION_7D -> "7일 이용 정지";
            case SUSPENSION_30D -> "30일 이용 정지";
            case BAN -> "영구 이용 정지";
        };
    }
}
