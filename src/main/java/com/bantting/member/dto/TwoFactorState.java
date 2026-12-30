package com.bantting.member.dto;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** @param role 관리자·모더레이터는 2단계 인증을 끌 수 없음 */
public record TwoFactorState(boolean enabled, @Nullable Instant enabledAt, String role) {}
