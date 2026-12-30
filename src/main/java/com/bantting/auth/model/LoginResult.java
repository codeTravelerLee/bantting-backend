package com.bantting.auth.model;

public enum LoginResult {
    SUCCESS,
    FAILURE,
    LOCKED,
    /** 비밀번호(또는 소셜)는 맞았고 2단계 인증 코드를 기다리는 중 */
    MFA_PENDING,
    /** 2단계 인증 코드가 틀림 */
    MFA_FAILURE
}
