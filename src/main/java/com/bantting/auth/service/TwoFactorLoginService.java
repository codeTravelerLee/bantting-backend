package com.bantting.auth.service;

import com.bantting.auth.dto.ClientInfo;
import com.bantting.auth.dto.PendingTwoFactor;
import com.bantting.auth.model.LoginHistory;
import com.bantting.auth.model.LoginMethod;
import com.bantting.auth.model.LoginResult;
import com.bantting.auth.repository.LoginHistoryRepository;
import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.redis.RedisKeys;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.security.SessionLoginHandler;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * 로그인 2단계 (AU-19).
 *
 * <ol>
 *   <li>begin: 비밀번호·소셜 확인이 끝나면 세션에 "코드 대기"만 적음. 로그인(SecurityContext 저장)은 아직 안 함
 *   <li>complete: 코드가 맞으면 그때 SessionLoginHandler로 진짜 로그인 — 세션 ID 교체(고정 공격 방지)도 이때 일어남
 * </ol>
 * 무차별 대입 방지: 대기 상태당 5번, 회원당 15분에 10번 틀리면 처음부터 다시. 대기 상태는 5분 뒤 만료.
 */
@Service
@RequiredArgsConstructor
public class TwoFactorLoginService {

    public static final String SESSION_ATTRIBUTE = "bantting.auth.pendingTwoFactor";
    static final Duration PENDING_TTL = Duration.ofMinutes(5);
    static final int MAX_FAILURES_PER_CHALLENGE = 5;
    static final int MAX_FAILURES_PER_MEMBER = 10;
    static final Duration MEMBER_WINDOW = Duration.ofMinutes(15);

    private final TwoFactorService twoFactorService;
    private final SessionLoginHandler sessionLoginHandler;
    private final LoginHistoryRepository loginHistoryRepository;
    private final StringRedisTemplate redis;
    private final RedisKeys keys;
    private final Clock clock;

    public void begin(
            HttpServletRequest request, MemberPrincipal principal, boolean rememberMe, LoginMethod method, String returnTo) {
        request.getSession().setAttribute(SESSION_ATTRIBUTE,
                new PendingTwoFactor(principal, rememberMe, method, returnTo, clock.instant().plus(PENDING_TTL), 0));
    }

    /** @return 로그인된 회원과 원래 가려던 곳 */
    public PendingTwoFactor complete(String code, HttpServletRequest request, HttpServletResponse response, ClientInfo client) {
        HttpSession session = request.getSession(false);
        PendingTwoFactor pending = session == null ? null
                : session.getAttribute(SESSION_ATTRIBUTE) instanceof PendingTwoFactor p ? p : null;
        if (pending == null || pending.expiresAt().isBefore(clock.instant())) {
            if (session != null) {
                session.removeAttribute(SESSION_ATTRIBUTE);
            }
            throw new BusinessException(ErrorCode.MFA_LOGIN_EXPIRED);
        }
        Long memberId = pending.principal().memberId();
        String failKey = keys.of("auth", "mfa-fail", memberId.toString());
        String recent = redis.opsForValue().get(failKey);
        if (recent != null && Integer.parseInt(recent) >= MAX_FAILURES_PER_MEMBER) {
            session.removeAttribute(SESSION_ATTRIBUTE);
            throw new BusinessException(ErrorCode.MFA_TOO_MANY_ATTEMPTS);
        }

        if (!twoFactorService.verifyCode(memberId, code)) {
            record(memberId, pending.method(), LoginResult.MFA_FAILURE, client);
            Long count = redis.opsForValue().increment(failKey);
            if (count != null && count == 1) {
                redis.expire(failKey, MEMBER_WINDOW);
            }
            PendingTwoFactor next = pending.failedOnce();
            if (next.failures() >= MAX_FAILURES_PER_CHALLENGE) {
                session.removeAttribute(SESSION_ATTRIBUTE);
                throw new BusinessException(ErrorCode.MFA_TOO_MANY_ATTEMPTS);
            }
            session.setAttribute(SESSION_ATTRIBUTE, next);
            throw new BusinessException(ErrorCode.TWO_FACTOR_CODE_INVALID);
        }

        session.removeAttribute(SESSION_ATTRIBUTE);
        sessionLoginHandler.login(pending.principal(), pending.rememberMe(), request, response);
        record(memberId, pending.method(), LoginResult.SUCCESS, client);
        return pending;
    }

    private void record(Long memberId, LoginMethod method, LoginResult result, ClientInfo client) {
        loginHistoryRepository.save(LoginHistory.of(memberId, method, result, client.ip(), client.userAgent(), clock.instant()));
    }
}
