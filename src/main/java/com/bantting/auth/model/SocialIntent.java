package com.bantting.auth.model;

/** 소셜 로그인 버튼을 누른 이유. 같은 콜백이 이걸 보고 다르게 동작함. */
public enum SocialIntent {
    /** 로그인 화면에서. 연결된 계정이 없으면 가입으로 넘어감. */
    LOGIN,
    /** 로그인한 사람이 설정에서 "구글 연결하기" */
    LINK,
    /** 비밀번호가 없는 사람이 민감한 작업 전에 본인 확인 */
    REAUTH
}
