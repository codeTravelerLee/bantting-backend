package com.bantting.global.security.otp;

import com.bantting.global.redis.RedisKeys;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 인증 앱 6자리 코드 확인. 로그인 2단계와 관리자 화면 진입이 같이 씀.
 * 같은 코드(같은 30초 칸)는 회원당 한 번만 통과함 — 어깨너머로 본 코드·가로챈 코드 재사용 방지.
 */
@Component
@RequiredArgsConstructor
public class OtpVerifier {

    private final SecretCipher cipher;
    private final StringRedisTemplate redis;
    private final RedisKeys keys;
    private final Clock clock;

    /** @param encryptedSecret DB에 저장된 암호문 */
    public boolean verify(Long memberId, byte[] encryptedSecret, String code) {
        return verifyPlain(memberId, cipher.decrypt(encryptedSecret), code);
    }

    /** 등록 중(아직 DB에 없는) 시크릿 확인용 */
    public boolean verifyPlain(Long memberId, byte[] secret, String code) {
        if (code == null || !code.matches("\\d{6}")) {
            return false;
        }
        long step = Totp.verify(secret, code, clock.instant().getEpochSecond());
        if (step < 0) {
            return false;
        }
        // 허용 범위(±1칸)를 넘을 때까지만 기억하면 됨
        Boolean fresh = redis.opsForValue().setIfAbsent(
                keys.of("otp", "used", memberId.toString(), Long.toString(step)), "1", Duration.ofMinutes(2));
        return Boolean.TRUE.equals(fresh);
    }
}
