package com.bantting.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.bantting.auth.dto.LoginStep;
import com.bantting.auth.dto.PendingSocialSignup;
import com.bantting.auth.dto.SocialLoginState;
import com.bantting.auth.model.LoginMethod;
import com.bantting.auth.model.SocialIntent;
import com.bantting.auth.model.SocialSessionAttributes;
import com.bantting.auth.service.SocialLoginService;
import com.bantting.auth.service.TwoFactorLoginService;
import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.security.SessionLoginHandler;
import com.bantting.global.security.SocialProvider;
import com.bantting.member.dto.SocialIdentity;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

class SocialLoginCallbackTest {

    final SocialLoginService socialLoginService = mock(SocialLoginService.class);
    final SessionLoginHandler sessionLoginHandler = mock(SessionLoginHandler.class);
    final TwoFactorLoginService twoFactorLoginService = mock(TwoFactorLoginService.class);
    final SocialLoginCallback callback =
            new SocialLoginCallback(socialLoginService, sessionLoginHandler, twoFactorLoginService, Clock.systemUTC());
    final SocialIdentity google = new SocialIdentity(SocialProvider.GOOGLE, "google-sub-1");
    final MemberPrincipal me = new MemberPrincipal(1L, UUID.randomUUID(), "USER");

    MockHttpServletRequest request = new MockHttpServletRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void 연결된_계정이_있으면_로그인하고_원래_화면으로() throws Exception {
        state(new SocialLoginState(SocialIntent.LOGIN, "/posts/1", true, null));
        given(socialLoginService.login(eq(google), any())).willReturn(Optional.of(new LoginStep(me, false)));

        succeed();

        verify(sessionLoginHandler).login(eq(me), eq(true), any(), any());
        assertThat(response.getRedirectedUrl()).isEqualTo("/posts/1");
    }

    @Test
    void 소셜_로그인도_2단계_인증을_건너뛰지_못한다() throws Exception {
        state(new SocialLoginState(SocialIntent.LOGIN, "/posts/1", true, null));
        given(socialLoginService.login(eq(google), any())).willReturn(Optional.of(new LoginStep(me, true)));

        succeed();

        verify(sessionLoginHandler, never()).login(any(), anyBoolean(), any(), any());
        verify(twoFactorLoginService).begin(any(), eq(me), eq(true), eq(LoginMethod.GOOGLE), eq("/posts/1"));
        assertThat(response.getRedirectedUrl()).isEqualTo("/login/2fa");
    }

    @Test
    void 연결된_계정이_없으면_자동_병합하지_않고_가입으로_보낸다() throws Exception {
        state(new SocialLoginState(SocialIntent.LOGIN, "/", true, null));
        given(socialLoginService.login(eq(google), any())).willReturn(Optional.empty());

        succeed();

        verify(sessionLoginHandler, never()).login(any(), anyBoolean(), any(), any());
        assertThat(response.getRedirectedUrl()).isEqualTo("/signup?social=google");
        assertThat(request.getSession().getAttribute(SocialSessionAttributes.PENDING_SIGNUP))
                .isInstanceOfSatisfying(PendingSocialSignup.class, p -> assertThat(p.identity()).isEqualTo(google));
    }

    @Test
    void 연결하면_설정_화면으로_돌아가고_로그인_유지를_되살린다() throws Exception {
        state(new SocialLoginState(SocialIntent.LINK, "/me/security", true, me));

        succeed();

        verify(socialLoginService).link(me, google);
        verify(sessionLoginHandler).keepRememberMe(any(), any(), eq(me));
        assertThat(response.getRedirectedUrl()).isEqualTo("/me/security?linked=google");
    }

    @Test
    void 이미_남의_계정에_연결된_소셜이면_오류_코드를_붙여_돌려보낸다() throws Exception {
        state(new SocialLoginState(SocialIntent.LINK, "/me/security", true, me));
        willThrow(new BusinessException(ErrorCode.SOCIAL_ALREADY_LINKED)).given(socialLoginService).link(me, google);

        succeed();

        assertThat(response.getRedirectedUrl()).isEqualTo("/me/security?socialError=SOCIAL_ALREADY_LINKED");
    }

    @Test
    void 상태는_한_번_쓰면_지워진다() throws Exception {
        state(new SocialLoginState(SocialIntent.REAUTH, "/me/security", false, me));
        succeed();
        assertThat(request.getSession().getAttribute(SocialSessionAttributes.STATE)).isNull();
    }

    private void state(SocialLoginState state) {
        request.getSession().setAttribute(SocialSessionAttributes.STATE, state);
    }

    private void succeed() throws Exception {
        var idToken = new OidcIdToken(
                "token", Instant.now(), Instant.now().plusSeconds(60), Map.of("sub", google.subject(), "iss", "https://accounts.google.com"));
        var user = new DefaultOidcUser(List.of(new SimpleGrantedAuthority("OIDC_USER")), idToken);
        var token = new OAuth2AuthenticationToken(user, user.getAuthorities(), "google");
        callback.successHandler().onAuthenticationSuccess(request, response, token);
    }
}
