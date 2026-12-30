package com.bantting.auth.dto;

import com.bantting.global.security.MemberPrincipal;

/** 1단계(비밀번호·소셜) 결과. twoFactorRequired면 아직 로그인시키지 말고 코드를 받음. */
public record LoginStep(MemberPrincipal principal, boolean twoFactorRequired) {}
