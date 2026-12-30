package com.bantting.auth.dto;

import com.bantting.member.dto.MemberResponse;

/** @param returnTo 로그인 후 갈 곳 (서버가 이미 같은 사이트 경로인지 확인한 값) */
public record TwoFactorLoginResponse(MemberResponse me, String returnTo) {}
