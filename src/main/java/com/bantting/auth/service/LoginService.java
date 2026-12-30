package com.bantting.auth.service;

import com.bantting.auth.dto.ClientInfo;
import com.bantting.auth.dto.LoginStep;
import com.bantting.auth.model.LoginHistory;
import com.bantting.auth.model.LoginMethod;
import com.bantting.auth.model.LoginResult;
import com.bantting.auth.model.SchoolEmail;
import com.bantting.auth.repository.LoginHistoryRepository;
import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.member.dto.LoginCandidate;
import com.bantting.member.service.MemberLoginService;
import com.bantting.school.dto.SchoolEmailDomainInfo;
import com.bantting.school.service.SchoolService;
import java.time.Clock;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 비밀번호 로그인 판단. 트랜잭션 없이 돎:
 * 회원 읽기(짧은 tx) → Argon2 대조(tx 밖, 수십~수백 ms) → 결과 기록(짧은 tx).
 *
 * <p>실패를 트랜잭션 안에서 예외로 던지면 실패 횟수 증가까지 롤백됨. 그래서 기록을 먼저 커밋하고 그 다음에 예외를 던짐.
 */
@Service
public class LoginService {

    private final SchoolService schoolService;
    private final MemberLoginService memberLoginService;
    private final PasswordEncoder passwordEncoder;
    private final LoginRateLimiter rateLimiter;
    private final LoginHistoryRepository loginHistoryRepository;
    private final Clock clock;

    /** 없는 계정에도 같은 시간만큼 해시를 돌리려고 쓰는 가짜 해시 (응답 시간으로 가입 여부를 알아내지 못하게) */
    private final String dummyHash;

    public LoginService(
            SchoolService schoolService,
            MemberLoginService memberLoginService,
            PasswordEncoder passwordEncoder,
            LoginRateLimiter rateLimiter,
            LoginHistoryRepository loginHistoryRepository,
            Clock clock) {
        this.schoolService = schoolService;
        this.memberLoginService = memberLoginService;
        this.passwordEncoder = passwordEncoder;
        this.rateLimiter = rateLimiter;
        this.loginHistoryRepository = loginHistoryRepository;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("timing-equalizer-not-a-real-password");
    }

    /** 비밀번호까지 확인. 2단계 인증을 켠 회원이면 twoFactorRequired=true (아직 로그인시키지 않음). */
    public LoginStep login(String rawEmail, String password, ClientInfo client) {
        rateLimiter.check(client.ip());

        Optional<LoginCandidate> found = findCandidate(rawEmail);
        if (found.isEmpty()) {
            passwordEncoder.matches(password, dummyHash);
            record(null, LoginResult.FAILURE, client);
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
        LoginCandidate candidate = found.get();

        // 잠겨 있으면 비밀번호를 대조하지도 않음. 잠금 중에도 맞혀 볼 수 있으면 잠금이 의미가 없음.
        if (candidate.locked()) {
            record(candidate.memberId(), LoginResult.LOCKED, client);
            throw new BusinessException(ErrorCode.LOGIN_LOCKED);
        }
        String hash = candidate.passwordHash();
        if (hash == null) {
            passwordEncoder.matches(password, dummyHash);
            record(candidate.memberId(), LoginResult.FAILURE, client);
            throw new BusinessException(ErrorCode.LOGIN_PASSWORD_NOT_SET);
        }
        if (!passwordEncoder.matches(password, hash)) {
            memberLoginService.recordFailure(candidate.memberId());
            record(candidate.memberId(), LoginResult.FAILURE, client);
            throw new BusinessException(ErrorCode.LOGIN_FAILED);
        }
        // 정지 여부는 비밀번호가 맞은 뒤에 알려줌. 먼저 알려주면 비밀번호 없이 "이 계정은 정지됨"을 알 수 있음.
        if (candidate.banned()) {
            record(candidate.memberId(), LoginResult.FAILURE, client);
            throw new BusinessException(ErrorCode.MEMBER_BANNED);
        }

        memberLoginService.recordSuccess(candidate.memberId(), upgradedHash(hash, password));
        record(candidate.memberId(), candidate.twoFactorEnabled() ? LoginResult.MFA_PENDING : LoginResult.SUCCESS, client);
        return new LoginStep(
                new MemberPrincipal(candidate.memberId(), candidate.publicId(), candidate.role()), candidate.twoFactorEnabled());
    }

    /** 로그인한 사람이 민감한 작업 전에 비밀번호를 다시 확인함. 틀리면 로그인 실패와 같이 셈. */
    public void reauthenticate(Long memberId, String password) {
        LoginCandidate candidate = memberLoginService.getCandidate(memberId);
        if (candidate.locked()) {
            throw new BusinessException(ErrorCode.LOGIN_LOCKED);
        }
        String hash = candidate.passwordHash();
        if (hash == null) {
            throw new BusinessException(ErrorCode.LOGIN_PASSWORD_NOT_SET);
        }
        if (!passwordEncoder.matches(password, hash)) {
            memberLoginService.recordFailure(memberId);
            throw new BusinessException(ErrorCode.REAUTH_PASSWORD_MISMATCH);
        }
    }

    private Optional<LoginCandidate> findCandidate(String rawEmail) {
        SchoolEmail email;
        try {
            email = SchoolEmail.of(rawEmail);
        } catch (BusinessException e) {
            return Optional.empty();
        }
        Optional<SchoolEmailDomainInfo> domain = schoolService.findByEmailDomain(email.domain());
        // 어느 도메인 주소로 입력해도 계정 키로 찾음 (ADR 0003)
        return domain.flatMap(d ->
                memberLoginService.findCandidate(d.school().id(), email.accountKey(d.localPartGroup())));
    }

    private @Nullable String upgradedHash(String hash, String password) {
        return passwordEncoder.upgradeEncoding(hash) ? passwordEncoder.encode(password) : null;
    }

    private void record(@Nullable Long memberId, LoginResult result, ClientInfo client) {
        loginHistoryRepository.save(
                LoginHistory.of(memberId, LoginMethod.PASSWORD, result, client.ip(), client.userAgent(), clock.instant()));
    }
}
