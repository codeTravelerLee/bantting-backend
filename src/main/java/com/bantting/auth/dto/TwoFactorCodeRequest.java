package com.bantting.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param code 인증 앱 6자리, 또는 복구 코드(ABCDE-FGHJK) */
public record TwoFactorCodeRequest(@NotBlank @Size(max = 20) String code) {}
