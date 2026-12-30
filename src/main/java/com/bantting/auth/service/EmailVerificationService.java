package com.bantting.auth.service;

import com.bantting.auth.dto.EmailVerificationConfirmResponse;
import com.bantting.auth.model.SchoolEmail;
import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.id.Hashes;
import com.bantting.global.mail.AppMailer;
import com.bantting.global.redis.RedisKeys;
import com.bantting.member.service.MemberRegistrationService;
import com.bantting.school.dto.SchoolEmailDomainInfo;
import com.bantting.school.service.SchoolService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * 가입용 학교 메일 인증 (AU-02). 상태는 전부 Redis에 두고 TTL로 저절로 사라지게 함.
 *
 * <pre>
 * {env}:verify:signup:{emailHash}    hash {code: sha256, attempts: n}   10분
 * {env}:verify:cooldown:{emailHash}  "1"                                1분  (재전송 간격)
 * {env}:verify:daily:{emailHash}     n                                  24시간 (하루 발송 상한)
 * {env}:verify:token:{token}         email                              30분 (인증 완료 → 가입 폼 제출까지)
 * </pre>
 */
@Service
public class EmailVerificationService {

    static final Duration CODE_TTL = Duration.ofMinutes(10);
    static final Duration COOLDOWN = Duration.ofMinutes(1);
    static final Duration TOKEN_TTL = Duration.ofMinutes(30);
    static final int MAX_ATTEMPTS = 5;
    static final int DAILY_LIMIT = 10;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redis;
    private final RedisKeys keys;
    private final AppMailer mailer;
    private final MemberRegistrationService memberRegistrationService;
    private final SchoolService schoolService;

    public EmailVerificationService(
            StringRedisTemplate redis,
            RedisKeys keys,
            AppMailer mailer,
            MemberRegistrationService memberRegistrationService,
            SchoolService schoolService) {
        this.redis = redis;
        this.keys = keys;
        this.mailer = mailer;
        this.memberRegistrationService = memberRegistrationService;
        this.schoolService = schoolService;
    }

    public void sendSignupCode(String rawEmail) {
        SchoolEmail email = SchoolEmail.of(rawEmail);
        SchoolEmailDomainInfo domain = requireSchool(email);
        String accountKey = email.accountKey(domain.localPartGroup());
        // 쿨다운·하루 상한은 메일 주소가 아니라 "사람" 단위로 셈.
        // 주소 단위면 hong+1@, hong+2@ ... 로 같은 메일함에 무한정 보낼 수 있음.
        String id = SchoolEmail.hash(domain.school().id() + ":" + accountKey);

        // SET NX EX: 1분 안에 이미 보냈으면 실패. 확인과 기록이 한 명령이라 동시 요청에도 안전함.
        Boolean first = redis.opsForValue().setIfAbsent(keys.of("verify", "cooldown", id), "1", COOLDOWN);
        if (!Boolean.TRUE.equals(first)) {
            throw new BusinessException(ErrorCode.VERIFICATION_COOLDOWN);
        }
        String dailyKey = keys.of("verify", "daily", id);
        Long sentToday = redis.opsForValue().increment(dailyKey);
        if (sentToday != null && sentToday == 1) {
            redis.expire(dailyKey, Duration.ofDays(1));
        }
        if (sentToday != null && sentToday > DAILY_LIMIT) {
            throw new BusinessException(ErrorCode.VERIFICATION_DAILY_LIMIT);
        }

        // 가입 여부를 응답으로 알려주면 "이 메일이 가입돼 있나"를 알아내는 데 악용됨.
        // 응답은 항상 같게 하고, 메일 내용만 다르게 보냄.
        var registered = memberRegistrationService.findRegisteredEmail(domain.school().id(), accountKey);
        if (registered.isPresent()) {
            // 어느 주소로 가입했는지 가린 채 알려줌 (h***@g.skku.edu). 받는 사람은 같은 아이디의 주인임.
            String maskedEmail = SchoolEmail.of(registered.get()).masked();
            mailer.send(
                    email.value(), "[반띵] 이미 가입된 계정이 있어요", "already-registered", Map.of("maskedEmail", maskedEmail));
            return;
        }

        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        String codeKey = keys.of("verify", "signup", email.hash());
        redis.opsForHash().putAll(codeKey, Map.of("code", sha256(code), "attempts", "0"));
        redis.expire(codeKey, CODE_TTL);

        mailer.send(
                email.value(),
                "[반띵] 인증번호 " + code,
                "verification-code",
                Map.of("code", code, "ttlMinutes", CODE_TTL.toMinutes()));
    }

    /** 코드가 맞으면 일회용 가입 토큰을 줌. 이후 가입 요청은 메일 대신 이 토큰으로 본인임을 증명함. */
    public EmailVerificationConfirmResponse confirmSignupCode(String rawEmail, String code) {
        SchoolEmail email = SchoolEmail.of(rawEmail);
        String codeKey = keys.of("verify", "signup", email.hash());
        Object stored = redis.opsForHash().get(codeKey, "code");
        if (stored == null) {
            throw new BusinessException(ErrorCode.VERIFICATION_EXPIRED);
        }

        // 먼저 시도 횟수를 올리고 비교함. 비교 후에 올리면 동시 요청으로 상한을 넘길 수 있음.
        long attempts = redis.opsForHash().increment(codeKey, "attempts", 1);
        if (attempts > MAX_ATTEMPTS) {
            redis.delete(codeKey);
            throw new BusinessException(ErrorCode.VERIFICATION_TOO_MANY_ATTEMPTS);
        }
        // 비교 시간이 일치 위치에 따라 달라지지 않게 상수 시간 비교
        boolean matches = MessageDigest.isEqual(
                stored.toString().getBytes(StandardCharsets.US_ASCII),
                sha256(code).getBytes(StandardCharsets.US_ASCII));
        if (!matches) {
            throw new BusinessException(
                    ErrorCode.VERIFICATION_CODE_MISMATCH,
                    "인증번호가 맞지 않아요. (%d번 남음)".formatted(MAX_ATTEMPTS - attempts));
        }

        redis.delete(codeKey);
        String token = randomToken();
        redis.opsForValue().set(keys.of("verify", "token", token), email.value(), TOKEN_TTL);
        var school = requireSchool(email).school();
        return new EmailVerificationConfirmResponse(token, TOKEN_TTL.toSeconds(), school.code(), school.name());
    }

    SchoolEmailDomainInfo requireSchool(SchoolEmail email) {
        return schoolService
                .findByEmailDomain(email.domain())
                .orElseThrow(() -> new BusinessException(ErrorCode.SCHOOL_EMAIL_UNSUPPORTED));
    }

    /** 토큰이 가리키는 메일. 소비는 가입이 성공한 뒤 {@link #consumeSignupToken}으로 함. */
    public SchoolEmail peekSignupToken(String token) {
        @Nullable String email = redis.opsForValue().get(keys.of("verify", "token", token));
        if (email == null) {
            throw new BusinessException(ErrorCode.VERIFICATION_TOKEN_INVALID);
        }
        return new SchoolEmail(email);
    }

    public void consumeSignupToken(String token) {
        redis.delete(keys.of("verify", "token", token));
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256(String value) {
        return Hashes.sha256Hex(value);
    }
}
