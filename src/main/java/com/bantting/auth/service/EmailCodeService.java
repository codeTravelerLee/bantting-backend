package com.bantting.auth.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.id.Hashes;
import com.bantting.global.mail.AppMailer;
import com.bantting.global.redis.RedisKeys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Map;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * 비밀번호 재설정·학기 재인증용 6자리 코드. 가입 인증(EmailVerificationService)과 같은 원리:
 * 해시 저장, 시도 횟수 먼저 증가, 상수 시간 비교, TTL, 1분 쿨다운.
 */
@Service
public class EmailCodeService {

    public enum Purpose {
        RESET("[반띵] 비밀번호 재설정 인증번호 "),
        REVERIFY("[반띵] 학기 재인증 인증번호 ");

        private final String subjectPrefix;

        Purpose(String subjectPrefix) {
            this.subjectPrefix = subjectPrefix;
        }
    }

    static final Duration CODE_TTL = Duration.ofMinutes(10);
    static final int MAX_ATTEMPTS = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redis;
    private final RedisKeys keys;
    private final AppMailer mailer;

    public EmailCodeService(StringRedisTemplate redis, RedisKeys keys, AppMailer mailer) {
        this.redis = redis;
        this.keys = keys;
        this.mailer = mailer;
    }

    /** @param subjectKey 쿨다운·코드를 묶는 키 (계정 키 등). 메일 주소가 달라도 같은 사람이면 같은 키 */
    public void send(Purpose purpose, String subjectKey, String toEmail) {
        String id = Hashes.shortSha256(subjectKey);
        Boolean first = redis.opsForValue().setIfAbsent(keys.of("code", purpose.name(), "cooldown", id), "1", Duration.ofMinutes(1));
        if (!Boolean.TRUE.equals(first)) {
            throw new BusinessException(ErrorCode.VERIFICATION_COOLDOWN);
        }
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        String codeKey = keys.of("code", purpose.name(), id);
        redis.opsForHash().putAll(codeKey, Map.of("code", Hashes.sha256Hex(code), "attempts", "0"));
        redis.expire(codeKey, CODE_TTL);
        mailer.send(toEmail, purpose.subjectPrefix + code, "verification-code", Map.of("code", code, "ttlMinutes", CODE_TTL.toMinutes()));
    }

    /** 맞으면 코드를 지움(일회용). 틀리면 EMAIL_CODE_INVALID — 만료와 오답을 구분하지 않음. */
    public void verify(Purpose purpose, String subjectKey, String code) {
        String codeKey = keys.of("code", purpose.name(), Hashes.shortSha256(subjectKey));
        Object stored = redis.opsForHash().get(codeKey, "code");
        if (stored == null) {
            throw new BusinessException(ErrorCode.EMAIL_CODE_INVALID);
        }
        long attempts = redis.opsForHash().increment(codeKey, "attempts", 1);
        if (attempts > MAX_ATTEMPTS) {
            redis.delete(codeKey);
            throw new BusinessException(ErrorCode.VERIFICATION_TOO_MANY_ATTEMPTS);
        }
        boolean matches = MessageDigest.isEqual(
                stored.toString().getBytes(StandardCharsets.US_ASCII),
                Hashes.sha256Hex(code).getBytes(StandardCharsets.US_ASCII));
        if (!matches) {
            throw new BusinessException(ErrorCode.EMAIL_CODE_INVALID);
        }
        redis.delete(codeKey);
    }
}
