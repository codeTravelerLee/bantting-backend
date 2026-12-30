package com.bantting.auth.dto;

/** 가입 폼 제출 때 돌려받을 일회용 토큰과, 캠퍼스 목록을 불러올 학교 코드. */
public record EmailVerificationConfirmResponse(
        String verificationToken, long expiresInSeconds, String schoolCode, String schoolName) {}
