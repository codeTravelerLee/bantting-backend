package com.bantting.member.dto;

import com.bantting.member.model.Gender;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * 가입 명령. auth 기능이 메일 인증·비밀번호 검사를 마친 뒤 member 기능에 넘김.
 * 비밀번호는 이미 해시된 값임 — member 기능은 평문 비밀번호를 보지 않음.
 * 소셜로 시작한 가입이면 socialIdentity가 있고, 비밀번호는 없을 수 있음.
 */
public record MemberRegistration(
        Long schoolId,
        Long campusId,
        String schoolEmail,
        String schoolAccountKey,
        @Nullable String passwordHash,
        String nickname,
        @Nullable Gender gender,
        Set<Long> agreedTermsIds,
        @Nullable SocialIdentity socialIdentity) {}
