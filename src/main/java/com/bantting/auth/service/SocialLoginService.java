package com.bantting.auth.service;

import com.bantting.auth.dto.ClientInfo;
import com.bantting.auth.dto.LoginStep;
import com.bantting.auth.model.LoginHistory;
import com.bantting.auth.model.LoginMethod;
import com.bantting.auth.model.LoginResult;
import com.bantting.auth.repository.LoginHistoryRepository;
import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.member.dto.LoginCandidate;
import com.bantting.member.dto.SocialIdentity;
import com.bantting.member.service.MemberIdentityService;
import java.time.Clock;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SocialLoginService {

    private final MemberIdentityService memberIdentityService;
    private final LoginHistoryRepository loginHistoryRepository;
    private final Clock clock;

    /** 연결된 회원이 있으면 1단계 결과, 없으면 empty (→ 가입으로). 2단계 인증을 켠 회원은 코드가 더 필요함. */
    public Optional<LoginStep> login(SocialIdentity identity, ClientInfo client) {
        Optional<LoginCandidate> found = memberIdentityService.findCandidate(identity);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        LoginCandidate candidate = found.get();
        if (candidate.banned()) {
            record(candidate.memberId(), identity, LoginResult.FAILURE, client);
            throw new BusinessException(ErrorCode.MEMBER_BANNED);
        }
        memberIdentityService.recordLogin(candidate.memberId());
        record(candidate.memberId(), identity,
                candidate.twoFactorEnabled() ? LoginResult.MFA_PENDING : LoginResult.SUCCESS, client);
        return Optional.of(new LoginStep(
                new MemberPrincipal(candidate.memberId(), candidate.publicId(), candidate.role()), candidate.twoFactorEnabled()));
    }

    public void link(MemberPrincipal principal, SocialIdentity identity) {
        memberIdentityService.link(principal.memberId(), identity);
    }

    public void reauthenticate(MemberPrincipal principal, SocialIdentity identity) {
        if (!memberIdentityService.isLinkedTo(principal.memberId(), identity)) {
            throw new BusinessException(ErrorCode.SOCIAL_ACCOUNT_MISMATCH);
        }
    }

    private void record(@Nullable Long memberId, SocialIdentity identity, LoginResult result, ClientInfo client) {
        LoginMethod method = LoginMethod.valueOf(identity.provider().name());
        loginHistoryRepository.save(
                LoginHistory.of(memberId, method, result, client.ip(), client.userAgent(), clock.instant()));
    }
}
