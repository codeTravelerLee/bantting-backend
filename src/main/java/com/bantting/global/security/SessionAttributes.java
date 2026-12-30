package com.bantting.global.security;

/** 로그인할 때 세션에 넣는 값. 기기 목록 화면과 재인증 판단에 씀. */
public final class SessionAttributes {

    public static final String USER_AGENT = "bantting.device.userAgent";
    public static final String IP = "bantting.device.ip";
    public static final String LOGIN_AT = "bantting.device.loginAt";
    /** 마지막으로 비밀번호(또는 소셜)로 본인 확인한 시각. 민감한 작업 전 10분 이내인지 봄 (AU-15). */
    public static final String AUTHENTICATED_AT = "bantting.auth.authenticatedAt";

    private SessionAttributes() {}
}
