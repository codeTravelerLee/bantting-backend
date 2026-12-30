package com.bantting.global.security;

import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

/**
 * 소셜 로그인 콜백 처리기. 구현은 auth 기능에 있음 — global이 auth를 직접 알면 기능 사이 순환이 생겨서
 * 인터페이스만 여기 두고 SecurityConfig는 이걸로 받음 (의존성 역전).
 */
public interface SocialLoginHandlers {

    AuthenticationSuccessHandler successHandler();

    AuthenticationFailureHandler failureHandler();
}
