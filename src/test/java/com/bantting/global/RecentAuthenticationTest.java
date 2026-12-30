package com.bantting.global;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bantting.global.error.BusinessException;
import com.bantting.global.security.RecentAuthentication;
import com.bantting.global.security.SessionAttributes;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

class RecentAuthenticationTest {

    final Instant now = Instant.parse("2026-12-04T12:00:00Z");
    final RecentAuthentication guard = new RecentAuthentication(Clock.fixed(now, ZoneOffset.UTC));

    @Test
    void 십분_안이면_통과() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionAttributes.AUTHENTICATED_AT, now.minus(Duration.ofMinutes(9)));
        assertThatCode(() -> guard.require(session)).doesNotThrowAnyException();
    }

    @Test
    void 십분이_지나면_재인증이_필요하다() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionAttributes.AUTHENTICATED_AT, now.minus(Duration.ofMinutes(11)));
        assertThatThrownBy(() -> guard.require(session)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 기록이_없으면_재인증이_필요하다() {
        assertThatThrownBy(() -> guard.require(new MockHttpSession())).isInstanceOf(BusinessException.class);
    }
}
