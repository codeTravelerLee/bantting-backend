package com.bantting.member.dto;

import jakarta.validation.constraints.Pattern;
import org.jspecify.annotations.Nullable;

/** 바꿀 것만 보냄 (PATCH) */
public record ProfileUpdateRequest(
        @Nullable @Pattern(regexp = "^[가-힣a-zA-Z0-9_]{2,12}$", message = "닉네임은 한글·영문·숫자·_ 2~12자예요.") String nickname,
        @Nullable String campusCode) {}
