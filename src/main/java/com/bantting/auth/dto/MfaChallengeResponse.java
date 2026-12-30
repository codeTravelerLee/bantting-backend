package com.bantting.auth.dto;

/** 비밀번호는 맞았고 2단계 인증 코드가 필요할 때 (HTTP 202). 세션엔 아직 로그인되지 않았음. */
public record MfaChallengeResponse(boolean mfaRequired) {

    public static final MfaChallengeResponse REQUIRED = new MfaChallengeResponse(true);
}
