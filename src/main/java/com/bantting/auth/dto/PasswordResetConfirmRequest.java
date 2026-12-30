package com.bantting.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PasswordResetConfirmRequest(
        @NotBlank @Size(max = 254) String email,
        @NotBlank @Pattern(regexp = "\\d{6}", message = "인증번호는 숫자 6자리예요.") String code,
        @NotNull @Size(min = 10, max = 64, message = "비밀번호는 10~64자예요.") String newPassword) {}
