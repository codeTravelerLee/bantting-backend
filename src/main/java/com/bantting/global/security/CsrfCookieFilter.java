package com.bantting.global.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Spring Security 6+는 CSRF 토큰을 "누가 읽을 때까지" 만들지 않음(지연 로딩). 서버 렌더링 폼은 템플릿이 읽어 주지만
 * SPA는 아무도 안 읽으니 XSRF-TOKEN 쿠키가 영영 안 생겨서 첫 POST가 403이 됨.
 * 매 요청마다 토큰을 한 번 건드려 쿠키를 심음.
 */
final class CsrfCookieFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken token) {
            token.getToken();
        }
        chain.doFilter(request, response);
    }
}
