package com.bantting.auth.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.redis.RedisKeys;
import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * IP당 로그인 시도 제한 (고정 윈도). 계정 잠금은 "한 계정을 여러 번", 이건 "여러 계정을 한 IP에서" 막음
 * (크리덴셜 스터핑).
 *
 * <p>캠퍼스 와이파이는 수천 명이 공인 IP 몇 개를 나눠 씀(NAT). 그래서 한도를 넉넉히 잡음.
 * 실제 클라이언트 IP는 ingress의 X-Forwarded-For에서 옴 (server.forward-headers-strategy=framework).
 */
@Component
class LoginRateLimiter {

    static final Duration WINDOW = Duration.ofMinutes(10);

    private final StringRedisTemplate redis;
    private final RedisKeys keys;
    private final int limit;

    /** qa 부하 테스트 때는 한 IP에서 수백 명이 로그인하므로 설정으로 올림 (docs/runbooks/load-test.md) */
    LoginRateLimiter(
            StringRedisTemplate redis,
            RedisKeys keys,
            @org.springframework.beans.factory.annotation.Value("${bantting.auth.login-rate-limit:100}") int limit) {
        this.redis = redis;
        this.keys = keys;
        this.limit = limit;
    }

    void check(String ip) {
        String key = keys.of("rate", "login", ip);
        Long count = redis.opsForValue().increment(key);
        if (count != null && count == 1) {
            redis.expire(key, WINDOW);
        }
        if (count != null && count > limit) {
            throw new BusinessException(ErrorCode.LOGIN_RATE_LIMITED);
        }
    }
}
