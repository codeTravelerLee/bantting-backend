package com.bantting.post.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/** 배달: amount(담은 금액), 공구: quantity(+option). 구독·한끼는 비워 둠. */
public record JoinRequest(
        @Nullable @Min(1000) @Max(1_000_000) Long amount,
        @Nullable @Min(1) @Max(100) Integer quantity,
        @Nullable @Size(max = 30) String option) {

    public static JoinRequest empty() {
        return new JoinRequest(null, null, null);
    }
}
