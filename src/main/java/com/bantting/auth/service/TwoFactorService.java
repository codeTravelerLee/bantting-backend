package com.bantting.auth.service;

import com.bantting.auth.dto.RecoveryCodesResponse;
import com.bantting.auth.dto.TwoFactorSetupResponse;
import com.bantting.auth.dto.TwoFactorStatusResponse;
import com.bantting.auth.model.RecoveryCode;
import com.bantting.auth.model.RecoveryCodes;
import com.bantting.auth.repository.RecoveryCodeRepository;
import com.bantting.global.config.AfterCommit;
import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.mail.AppMailer;
import com.bantting.global.redis.RedisKeys;
import com.bantting.global.security.otp.OtpVerifier;
import com.bantting.global.security.otp.SecretCipher;
import com.bantting.global.security.otp.Totp;
import com.bantting.member.dto.TwoFactorState;
import com.bantting.member.service.MemberCommandService;
import com.bantting.member.service.MemberQueryService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 2단계 인증 설정 (AU-19). 구글 OTP·Microsoft Authenticator 같은 인증 앱(TOTP, RFC 6238) — 외부 서비스·비용 없음.
 *
 * <pre>
 * 켜기:  setup(시크릿 만들어 Redis에 10분 보관, QR 주소 반환) → enable(앱의 코드로 확인 → DB 저장 + 복구 코드 10개)
 * 끄기:  disable(최근 재인증 + 현재 코드 또는 복구 코드)
 * </pre>
 * 확인 전에는 DB에 아무것도 쓰지 않음 — QR만 띄우고 그만둔 사람이 "켜진 줄 알았는데 잠긴" 상태가 되지 않게.
 */
@Service
@RequiredArgsConstructor
public class TwoFactorService {

    static final Duration SETUP_TTL = Duration.ofMinutes(10);

    private final MemberQueryService memberQueryService;
    private final MemberCommandService memberCommandService;
    private final RecoveryCodeRepository recoveryCodeRepository;
    private final OtpVerifier otpVerifier;
    private final SecretCipher cipher;
    private final StringRedisTemplate redis;
    private final RedisKeys keys;
    private final AppMailer mailer;
    private final Clock clock;

    @Value("${bantting.public-base-url}")
    private String publicBaseUrl;

    @Transactional(readOnly = true)
    public TwoFactorStatusResponse status(Long memberId) {
        TwoFactorState state = memberQueryService.getTwoFactorState(memberId);
        long remaining = state.enabled() ? recoveryCodeRepository.countByMemberIdAndUsedAtIsNull(memberId) : 0;
        return new TwoFactorStatusResponse(state.enabled(), state.enabledAt(), isStaff(state), remaining);
    }

    /** 새 시크릿. 다시 부르면 이전 QR은 무효가 됨. */
    public TwoFactorSetupResponse setup(Long memberId) {
        if (memberQueryService.getTwoFactorState(memberId).enabled()) {
            throw new BusinessException(ErrorCode.TWO_FACTOR_ALREADY_ENABLED);
        }
        byte[] secret = Totp.newSecret();
        redis.opsForValue().set(setupKey(memberId), Base64.getEncoder().encodeToString(cipher.encrypt(secret)), SETUP_TTL);
        String label = memberQueryService.getSchoolEmail(memberId);
        return new TwoFactorSetupResponse(
                Totp.otpauthUri(secret, label), groupBy4(Totp.base32(secret)), clock.instant().plus(SETUP_TTL));
    }

    @Transactional
    public RecoveryCodesResponse enable(Long memberId, String code) {
        if (memberQueryService.getTwoFactorState(memberId).enabled()) {
            throw new BusinessException(ErrorCode.TWO_FACTOR_ALREADY_ENABLED);
        }
        String stored = redis.opsForValue().get(setupKey(memberId));
        if (stored == null) {
            throw new BusinessException(ErrorCode.TWO_FACTOR_SETUP_EXPIRED);
        }
        byte[] encrypted = Base64.getDecoder().decode(stored);
        if (!otpVerifier.verifyPlain(memberId, cipher.decrypt(encrypted), code.strip())) {
            throw new BusinessException(ErrorCode.TWO_FACTOR_CODE_INVALID);
        }
        memberCommandService.enableTwoFactor(memberId, encrypted);
        redis.delete(setupKey(memberId));
        List<String> codes = replaceRecoveryCodes(memberId);
        notifyByMail(memberId, "2단계 인증이 켜졌어요. 이제 로그인할 때 인증 앱의 코드도 입력해요.");
        return new RecoveryCodesResponse(codes);
    }

    /** 관리자·모더레이터는 끌 수 없음 (관리자 화면 진입에 필요). */
    @Transactional
    public void disable(Long memberId, String code) {
        TwoFactorState state = requireEnabled(memberId);
        if (isStaff(state)) {
            throw new BusinessException(ErrorCode.TWO_FACTOR_REQUIRED_FOR_ROLE);
        }
        if (!verifyCode(memberId, code)) {
            throw new BusinessException(ErrorCode.TWO_FACTOR_CODE_INVALID);
        }
        memberCommandService.disableTwoFactor(memberId);
        recoveryCodeRepository.deleteAllOf(memberId);
        notifyByMail(memberId, "2단계 인증이 꺼졌어요. 직접 끄지 않았다면 바로 비밀번호를 바꿔 주세요.");
    }

    /** 복구 코드를 새로 만듦. 이전 코드는 모두 못 쓰게 됨. */
    @Transactional
    public RecoveryCodesResponse regenerateRecoveryCodes(Long memberId) {
        requireEnabled(memberId);
        return new RecoveryCodesResponse(replaceRecoveryCodes(memberId));
    }

    /**
     * 로그인 2단계·끄기에서 쓰는 확인. 6자리 숫자면 인증 앱 코드, 아니면 복구 코드(쓰면 소모).
     * 호출하는 쪽 트랜잭션 안에서 복구 코드 사용이 기록됨.
     */
    @Transactional
    public boolean verifyCode(Long memberId, String input) {
        String code = input.strip();
        if (code.matches("\\d{6}")) {
            byte[] secret = memberQueryService.getTwoFactorSecret(memberId);
            return secret != null && otpVerifier.verify(memberId, secret, code);
        }
        if (!RecoveryCodes.looksLikeRecoveryCode(code)) {
            return false;
        }
        return recoveryCodeRepository.findUnusedForUpdate(memberId, RecoveryCodes.hash(code))
                .map(c -> {
                    c.use(clock.instant());
                    return true;
                })
                .orElse(false);
    }

    private List<String> replaceRecoveryCodes(Long memberId) {
        recoveryCodeRepository.deleteAllOf(memberId);
        List<String> codes = RecoveryCodes.generate();
        Instant now = clock.instant();
        recoveryCodeRepository.saveAll(
                codes.stream().map(c -> RecoveryCode.of(memberId, RecoveryCodes.hash(c), now)).toList());
        return codes;
    }

    private TwoFactorState requireEnabled(Long memberId) {
        TwoFactorState state = memberQueryService.getTwoFactorState(memberId);
        if (!state.enabled()) {
            throw new BusinessException(ErrorCode.TWO_FACTOR_NOT_ENABLED);
        }
        return state;
    }

    /** 커밋된 뒤에만 보냄 (롤백됐는데 "켜졌어요" 메일이 가지 않게) */
    private void notifyByMail(Long memberId, String message) {
        String email = memberQueryService.getSchoolEmail(memberId);
        AfterCommit.run(() -> mailer.send(email, "[반띵] 보안 알림: " + message, "notification",
                Map.of("message", message, "link", publicBaseUrl + "/me/security")));
    }

    private static boolean isStaff(TwoFactorState state) {
        return !"USER".equals(state.role());
    }

    private String setupKey(Long memberId) {
        return keys.of("auth", "2fa-setup", memberId.toString());
    }

    static String groupBy4(String key) {
        return key.replaceAll("(.{4})(?!$)", "$1 ");
    }
}
