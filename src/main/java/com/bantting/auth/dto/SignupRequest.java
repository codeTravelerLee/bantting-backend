package com.bantting.auth.dto;

import com.bantting.member.model.Gender;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** 형식만 검사함. 업무 규칙(약관, 중복, 유출 비밀번호)은 서비스에서. */
public record SignupRequest(
        @NotBlank String verificationToken,
        // 길이만 강제함 (NIST 800-63B: 조합 규칙 대신 길이 + 유출 목록 검사). AU-06
        // 소셜로 시작한 가입이면 비워도 됨 (서비스에서 판단)
        @Nullable @Size(min = 10, max = 64, message = "비밀번호는 10~64자예요.") String password,
        @NotBlank
                @Pattern(regexp = "^[가-힣a-zA-Z0-9_]{2,12}$", message = "닉네임은 한글·영문·숫자·_ 2~12자예요.")
                String nickname,
        @NotBlank String campusCode,
        @Nullable Gender gender,
        @NotNull Set<Long> agreedTermsIds) {}
