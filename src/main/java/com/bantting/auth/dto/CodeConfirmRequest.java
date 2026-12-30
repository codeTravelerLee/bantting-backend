package com.bantting.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record CodeConfirmRequest(@NotBlank @Pattern(regexp = "\\d{6}", message = "인증번호는 숫자 6자리예요.") String code) {}
