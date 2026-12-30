package com.bantting.auth.dto;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * @param required 관리자·모더레이터는 끌 수 없음
 * @param recoveryCodesRemaining 아직 안 쓴 복구 코드 수 (꺼져 있으면 0)
 */
public record TwoFactorStatusResponse(
        boolean enabled, @Nullable Instant enabledAt, boolean required, long recoveryCodesRemaining) {}
