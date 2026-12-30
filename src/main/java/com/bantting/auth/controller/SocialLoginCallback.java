package com.bantting.auth.controller;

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
import com.bantting.global.security.SocialLoginHandlers;
import com.bantting.global.security.SocialProvider;
import com.bantting.member.dto.SocialIdentity;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 제공자에서 돌아온 뒤(ID 토큰 서명·iss·aud·nonce 검증은 Spring Security가 이미 끝냄) 의도에 따라 처리하고
 * 프론트 화면으로 리다이렉트함. 브라우저 이동이라 오류도 JSON이 아니라 {@code ?socialError=CODE}로 전함.
 */
@Component
public class SocialLoginCallback implements SocialLoginHandlers {

    private static final Logger log = LoggerFactory.getLogger(SocialLoginCallback.class);
    static final Duration PENDING_TTL = Duration.ofMinutes(30);

    private final SocialLoginService socialLoginService;
    private final SessionLoginHandler sessionLoginHandler;
    private final TwoFactorLoginService twoFactorLoginService;
    private final Clock clock;

    public SocialLoginCallback(
            SocialLoginService socialLoginService,
            SessionLoginHandler sessionLoginHandler,
            TwoFactorLoginService twoFactorLoginService,
            Clock clock) {
        this.socialLoginService = socialLoginService;
        this.sessionLoginHandler = sessionLoginHandler;
        this.twoFactorLoginService = twoFactorLoginService;
        this.clock = clock;
    }

    @Override
    public AuthenticationSuccessHandler successHandler() {
        return this::onSuccess;
    }

    @Override
    public AuthenticationFailureHandler failureHandler() {
        return (request, response, exception) -> {
            log.info("Social login failed: {}", exception.getMessage());
            SocialLoginState state = takeState(request).orElse(null);
            String back = state != null && state.intent() != SocialIntent.LOGIN ? state.returnTo() : "/login";
            response.sendRedirect(withParam(back, "socialError", "SOCIAL_LOGIN_FAILED"));
        };
    }

    private void onSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException {
        OAuth2AuthenticationToken token = (OAuth2AuthenticationToken) authentication;
        OidcUser user = (OidcUser) token.getPrincipal();
        SocialIdentity identity = new SocialIdentity(
                SocialProvider.fromRegistrationId(token.getAuthorizedClientRegistrationId()), user.getSubject());

        // 시작점을 거치지 않고 콜백에 온 경우(북마크 등)는 그냥 로그인으로 봄
        SocialLoginState state = takeState(request).orElse(new SocialLoginState(SocialIntent.LOGIN, "/", true, null));

        try {
            String target = switch (state.intent()) {
                case LOGIN -> handleLogin(identity, state, request, response);
                case LINK -> {
                    MemberPrincipal principal = requirePrincipal(state);
                    socialLoginService.link(principal, identity);
                    sessionLoginHandler.keepRememberMe(request, response, principal);
                    yield withParam(state.returnTo(), "linked", identity.provider().registrationId());
                }
                case REAUTH -> {
                    MemberPrincipal principal = requirePrincipal(state);
                    socialLoginService.reauthenticate(principal, identity);
                    sessionLoginHandler.markReauthenticated(request);
                    sessionLoginHandler.keepRememberMe(request, response, principal);
                    yield withParam(state.returnTo(), "reauthenticated", "1");
                }
            };
            response.sendRedirect(target);
        } catch (BusinessException e) {
            if (state.principal() != null) {
                sessionLoginHandler.keepRememberMe(request, response, state.principal());
            }
            String back = state.intent() == SocialIntent.LOGIN ? "/login" : state.returnTo();
            response.sendRedirect(withParam(back, "socialError", e.errorCode().name()));
        }
    }

    private String handleLogin(
            SocialIdentity identity, SocialLoginState state, HttpServletRequest request, HttpServletResponse response) {
        Optional<LoginStep> step = socialLoginService.login(identity, AuthController.clientInfo(request));
        if (step.isPresent()) {
            if (step.get().twoFactorRequired()) {
                // 소셜 로그인도 2단계를 건너뛰지 못함. 코드 입력 화면으로 보내고, 성공하면 returnTo로
                twoFactorLoginService.begin(request, step.get().principal(), state.rememberMe(),
                        LoginMethod.valueOf(identity.provider().name()), state.returnTo());
                return "/login/2fa";
            }
            sessionLoginHandler.login(step.get().principal(), state.rememberMe(), request, response);
            return state.returnTo();
        }
        // 연결된 계정 없음 → 자동 병합하지 않고, 학교 메일 인증을 거쳐 이 소셜 계정과 함께 가입시킴
        request.getSession()
                .setAttribute(
                        SocialSessionAttributes.PENDING_SIGNUP,
                        new PendingSocialSignup(identity, clock.instant().plus(PENDING_TTL)));
        return withParam("/signup", "social", identity.provider().registrationId());
    }

    private static MemberPrincipal requirePrincipal(SocialLoginState state) {
        if (state.principal() == null) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED);
        }
        return state.principal();
    }

    /** 상태는 한 번만 씀 (꺼내면서 지움). 같은 콜백 URL을 다시 열어도 이전 의도가 재사용되지 않게. */
    private static Optional<SocialLoginState> takeState(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return Optional.empty();
        }
        Object state = session.getAttribute(SocialSessionAttributes.STATE);
        session.removeAttribute(SocialSessionAttributes.STATE);
        return state instanceof SocialLoginState s ? Optional.of(s) : Optional.empty();
    }

    private static String withParam(String path, String name, String value) {
        return UriComponentsBuilder.fromUriString(path).queryParam(name, value).build().toUriString();
    }
}
