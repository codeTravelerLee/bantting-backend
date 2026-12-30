package com.bantting.global.redis;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Redis 키는 반드시 이걸로 만듦. qa와 prod가 같은 조직 Redis를 쓰므로 환경 접두사가 필수임 (IN-06).
 * 예: {@code keys.of("verify", "code", hash)} → {@code prod:verify:code:ab12...}
 */
@Component
public class RedisKeys {

    private final String env;

    public RedisKeys(@Value("${bantting.env}") String env) {
        this.env = env;
    }

    public String of(String... parts) {
        return env + ":" + String.join(":", parts);
    }
}
