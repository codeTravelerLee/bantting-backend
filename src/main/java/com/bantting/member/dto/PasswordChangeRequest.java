package com.bantting.member.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PasswordChangeRequest(@NotNull @Size(min = 10, max = 64, message = "비밀번호는 10~64자예요.") String newPassword) {}
