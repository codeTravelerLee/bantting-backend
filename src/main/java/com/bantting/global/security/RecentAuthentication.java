package com.bantting.global.security;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * 비밀번호 변경, 송금 수단 변경, 탈퇴처럼 민감한 작업 전에 "10분 안에 본인 확인했는지" 봄 (AU-15).
 * 30일 로그인 유지 세션을 훔친 사람이 계정을 통째로 가져가지 못하게 함.
 */
@Component
public class RecentAuthentication {

    static final Duration WINDOW = Duration.ofMinutes(10);

    private final Clock clock;

    public RecentAuthentication(Clock clock) {
        this.clock = clock;
    }

    public void require(HttpSession session) {
        if (!(session.getAttribute(SessionAttributes.AUTHENTICATED_AT) instanceof Instant at)
                || at.plus(WINDOW).isBefore(clock.instant())) {
            throw new BusinessException(ErrorCode.REAUTH_REQUIRED);
        }
    }
}
