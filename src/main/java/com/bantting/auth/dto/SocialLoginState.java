package com.bantting.auth.dto;

import com.bantting.auth.model.SocialIntent;
import com.bantting.global.security.MemberPrincipal;
import java.io.Serial;
import java.io.Serializable;
import org.jspecify.annotations.Nullable;

/**
 * 제공자로 떠나기 전에 세션에 적어 두고, 돌아왔을 때 읽는 메모.
 *
 * @param principal LINK·REAUTH일 때 떠나기 전의 로그인 사용자
 * @param returnTo 끝나고 돌려보낼 프론트 경로 (같은 사이트 상대 경로만)
 */
public record SocialLoginState(
        SocialIntent intent, String returnTo, boolean rememberMe, @Nullable MemberPrincipal principal)
        implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;
}
