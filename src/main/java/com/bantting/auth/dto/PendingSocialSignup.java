package com.bantting.auth.dto;

import com.bantting.member.dto.SocialIdentity;
import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** 소셜 계정은 확인했지만 연결된 반띵 계정이 없을 때. 학교 메일 인증을 마치면 이 계정과 함께 가입됨. */
public record PendingSocialSignup(SocialIdentity identity, Instant expiresAt) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public boolean isValid(Instant now) {
        return expiresAt.isAfter(now);
    }
}
