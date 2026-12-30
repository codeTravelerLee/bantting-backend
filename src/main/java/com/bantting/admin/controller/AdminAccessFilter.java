package com.bantting.admin.controller;

import com.bantting.global.error.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * /api/admin/** 의 추가 관문 (AU-18). 역할 검사(MODERATOR·ADMIN)는 Spring Security가 먼저 하고, 여기서는:
 * 1) 허용 IP 대역 — ingress에서도 막지만 앱에서도 한 번 더 (설정 실수 대비, 심층 방어)
 * 2) 세션에서 12시간 안에 TOTP를 통과했는지 (/api/admin/totp/** 는 예외)
 */
@Component
public class AdminAccessFilter extends OncePerRequestFilter {

    public static final String TOTP_VERIFIED_AT = "bantting.admin.totpVerifiedAt";
    static final Duration TOTP_VALIDITY = Duration.ofHours(12);

    private final List<IpAddressMatcher> allowed;
    private final Clock clock;

    public AdminAccessFilter(@Value("${bantting.admin.allowed-cidrs:127.0.0.1/32,::1/128,10.0.0.0/8,172.16.0.0/12,192.168.0.0/16}") String cidrs, ObjectProvider<Clock> clock) {
        this.allowed = Arrays.stream(cidrs.split(",")).map(String::strip).filter(s -> !s.isEmpty()).map(IpAddressMatcher::new).toList();
        // 웹 슬라이스 테스트에는 Clock 빈이 없을 수 있음
        this.clock = clock.getIfAvailable(Clock::systemUTC);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/admin/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (allowed.stream().noneMatch(m -> m.matches(request))) {
            reject(response, ErrorCode.ADMIN_IP_FORBIDDEN);
            return;
        }
        if (!request.getRequestURI().startsWith("/api/admin/totp/")) {
            HttpSession session = request.getSession(false);
            Object at = session == null ? null : session.getAttribute(TOTP_VERIFIED_AT);
            if (!(at instanceof Instant verifiedAt) || verifiedAt.plus(TOTP_VALIDITY).isBefore(clock.instant())) {
                reject(response, ErrorCode.ADMIN_TOTP_REQUIRED);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static void reject(HttpServletResponse response, ErrorCode code) throws IOException {
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"status\":%d,\"code\":\"%s\",\"detail\":\"%s\"}"
                .formatted(code.status().value(), code.name(), code.defaultMessage()));
    }
}
