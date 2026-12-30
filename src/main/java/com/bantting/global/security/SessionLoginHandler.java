package com.bantting.global.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.session.security.web.authentication.SpringSessionRememberMeServices;
import org.springframework.stereotype.Component;

/**
 * 본인 확인이 끝난 회원을 세션에 로그인시킴. formLogin을 안 쓰고(JSON API) 직접 로그인하므로,
 * formLogin이 해 주던 일을 여기서 빠짐없이 함:
 *
 * <ol>
 *   <li>세션 ID 교체 — 세션 고정 공격 방지 (로그인 전 ID를 공격자가 심어 둘 수 있음)
 *   <li>CSRF 토큰 교체 — 로그인 전 토큰을 로그인 후에 재사용하지 못하게
 *   <li>SecurityContext를 세션에 명시적으로 저장 — Spring Security 6+는 자동 저장하지 않음
 *   <li>"로그인 유지"면 세션 만료를 30일로 늘리고 쿠키에 Max-Age를 붙임 (AU-11)
 * </ol>
 */
@Component
public class SessionLoginHandler {

    private static final int USER_AGENT_MAX = 500;

    /** 로그인 유지 기간 (AU-11) */
    public static final int REMEMBER_ME_SECONDS = 30 * 24 * 60 * 60;

    private final SecurityContextHolderStrategy contextHolder = SecurityContextHolder.getContextHolderStrategy();
    private final SecurityContextRepository contextRepository = new HttpSessionSecurityContextRepository();
    private final SessionAuthenticationStrategy sessionStrategy;
    private final SpringSessionRememberMeServices rememberMeServices;
    private final Clock clock;

    public SessionLoginHandler(CsrfTokenRepository csrfTokenRepository, Clock clock) {
        this.sessionStrategy = new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(), new CsrfAuthenticationStrategy(csrfTokenRepository)));
        this.rememberMeServices = new SpringSessionRememberMeServices();
        this.rememberMeServices.setAlwaysRemember(true); // 호출 여부로 판단함 (요청 파라미터 대신)
        this.rememberMeServices.setValiditySeconds(REMEMBER_ME_SECONDS);
        this.clock = clock;
    }

    public void login(MemberPrincipal principal, boolean rememberMe, HttpServletRequest request, HttpServletResponse response) {
        var authentication =
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.authorities());

        sessionStrategy.onAuthentication(authentication, request, response);

        SecurityContext context = contextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        contextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);

        HttpSession session = request.getSession();
        session.setAttribute(SessionAttributes.USER_AGENT, truncate(request.getHeader("User-Agent")));
        session.setAttribute(SessionAttributes.IP, request.getRemoteAddr());
        session.setAttribute(SessionAttributes.LOGIN_AT, clock.instant());
        session.setAttribute(SessionAttributes.AUTHENTICATED_AT, clock.instant());

        if (rememberMe) {
            rememberMeServices.loginSuccess(request, response, authentication);
        }
    }

    /** 비밀번호(또는 연결된 소셜)로 다시 확인했을 때. 세션은 그대로 두고 확인 시각만 갱신함. */
    public void markReauthenticated(HttpServletRequest request) {
        request.getSession().setAttribute(SessionAttributes.AUTHENTICATED_AT, clock.instant());
    }

    /**
     * 소셜 연결·재인증처럼 "로그인 상태로 제공자에 다녀온" 경우. 돌아오는 과정에서 Spring Security가 세션 ID를
     * 바꾸면서 쿠키를 새로 쓰는데, 이때 로그인 유지(Max-Age)가 빠져 브라우저 세션 쿠키로 바뀜.
     * 세션이 30일짜리였으면 다시 30일 쿠키로 써 줌.
     */
    public void keepRememberMe(HttpServletRequest request, HttpServletResponse response, MemberPrincipal principal) {
        HttpSession session = request.getSession(false);
        if (session != null && session.getMaxInactiveInterval() >= REMEMBER_ME_SECONDS) {
            rememberMeServices.loginSuccess(
                    request,
                    response,
                    UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.authorities()));
        }
    }

    private static String truncate(String value) {
        if (value == null) {
            return "알 수 없음";
        }
        return value.length() > USER_AGENT_MAX ? value.substring(0, USER_AGENT_MAX) : value;
    }
}
