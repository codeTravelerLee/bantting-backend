package com.bantting.member.dto;

import com.bantting.global.security.SocialProvider;
import java.io.Serial;
import java.io.Serializable;

/** 제공자 + sub. 가입 대기 중에는 세션에 들어가므로 Serializable. */
public record SocialIdentity(SocialProvider provider, String subject) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
