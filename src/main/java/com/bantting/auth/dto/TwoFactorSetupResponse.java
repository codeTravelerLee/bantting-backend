package com.bantting.auth.dto;

import java.time.Instant;

/**
 * @param otpauthUri QR 코드로 보여줄 내용 (인증 앱이 읽음)
 * @param manualKey QR을 못 찍을 때 직접 입력할 키 (4자씩 띄어 씀)
 * @param expiresAt 이 시각까지 코드로 확인해야 켜짐
 */
public record TwoFactorSetupResponse(String otpauthUri, String manualKey, Instant expiresAt) {}
