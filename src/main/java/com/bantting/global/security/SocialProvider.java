package com.bantting.global.security;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import java.util.Locale;

/** 소셜 로그인 제공자. registrationId(소문자)가 URL과 Spring Security 설정에 쓰임. */
public enum SocialProvider {
    GOOGLE,
    KAKAO;

    public String registrationId() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static SocialProvider fromRegistrationId(String id) {
        for (SocialProvider provider : values()) {
            if (provider.registrationId().equals(id)) {
                return provider;
            }
        }
        throw new BusinessException(ErrorCode.SOCIAL_PROVIDER_UNSUPPORTED);
    }
}
