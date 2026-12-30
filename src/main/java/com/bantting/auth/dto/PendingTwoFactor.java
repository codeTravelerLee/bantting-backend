package com.bantting.auth.dto;

import com.bantting.auth.model.LoginMethod;
import com.bantting.global.security.MemberPrincipal;
import java.io.Serializable;
import java.time.Instant;

/**
 * 비밀번호(또는 소셜)는 통과했고 2단계 코드를 기다리는 상태. 세션(Redis)에 저장되므로 Serializable.
 * 이 상태의 세션은 로그인된 게 아님 — SecurityContext가 비어 있어 다른 API는 모두 401.
 *
 * @param returnTo 소셜 로그인에서 원래 가려던 화면
 */
public record PendingTwoFactor(
        MemberPrincipal principal, boolean rememberMe, LoginMethod method, String returnTo, Instant expiresAt, int failures)
        implements Serializable {

    public PendingTwoFactor failedOnce() {
        return new PendingTwoFactor(principal, rememberMe, method, returnTo, expiresAt, failures + 1);
    }
}
