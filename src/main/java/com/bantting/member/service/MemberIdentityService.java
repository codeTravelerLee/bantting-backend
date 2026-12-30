package com.bantting.member.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.security.SocialProvider;
import com.bantting.member.dto.LoginCandidate;
import com.bantting.member.dto.LoginMethodsResponse;
import com.bantting.member.dto.SocialIdentity;
import com.bantting.member.model.Member;
import com.bantting.member.model.MemberIdentity;
import com.bantting.member.repository.MemberIdentityRepository;
import com.bantting.member.repository.MemberRepository;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 소셜 계정 연결. "자동 병합 없음"(AU-05): 제공자가 주는 이메일로 기존 회원을 찾아 붙이지 않음.
 * 연결은 (1) 로그인한 사람이 직접 연결하거나 (2) 소셜로 시작해 학교 메일 인증까지 마친 가입에서만 생김.
 */
@Service
@RequiredArgsConstructor
public class MemberIdentityService {

    private final MemberIdentityRepository identityRepository;
    private final MemberRepository memberRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Optional<LoginCandidate> findCandidate(SocialIdentity identity) {
        return identityRepository
                .findByProviderAndProviderSubject(identity.provider(), identity.subject())
                .flatMap(i -> memberRepository.findById(i.getMemberId()))
                .map(m -> LoginCandidate.of(m, clock.instant()));
    }

    @Transactional
    public void recordLogin(Long memberId) {
        memberRepository.recordSocialLogin(memberId, clock.instant());
    }

    /** 이미 내 계정에 연결돼 있으면 아무 일도 안 함 (같은 버튼을 두 번 눌러도 안전 — 멱등). */
    @Transactional
    public void link(Long memberId, SocialIdentity identity) {
        Optional<MemberIdentity> existing =
                identityRepository.findByProviderAndProviderSubject(identity.provider(), identity.subject());
        if (existing.isPresent()) {
            if (existing.get().getMemberId().equals(memberId)) {
                return;
            }
            throw new BusinessException(ErrorCode.SOCIAL_ALREADY_LINKED);
        }
        // 같은 제공자의 다른 계정이 이미 연결돼 있으면 막음 (uk_member_identity_member_provider)
        if (identityRepository.findByMemberIdAndProvider(memberId, identity.provider()).isPresent()) {
            throw new BusinessException(ErrorCode.SOCIAL_ALREADY_LINKED, "이미 다른 %s 계정이 연결돼 있어요. 먼저 해제해 주세요."
                    .formatted(identity.provider() == SocialProvider.GOOGLE ? "구글" : "카카오"));
        }
        try {
            identityRepository.saveAndFlush(MemberIdentity.link(memberId, identity.provider(), identity.subject()));
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.SOCIAL_ALREADY_LINKED);
        }
    }

    /** 재인증: 지금 돌아온 소셜 계정이 이 회원에게 연결된 것인지 */
    @Transactional(readOnly = true)
    public boolean isLinkedTo(Long memberId, SocialIdentity identity) {
        return identityRepository
                .findByProviderAndProviderSubject(identity.provider(), identity.subject())
                .filter(i -> i.getMemberId().equals(memberId))
                .isPresent();
    }

    /** 마지막 로그인 수단은 못 지움. 지우면 그 계정에 다시는 들어올 수 없음. */
    @Transactional
    public void unlink(Long memberId, SocialProvider provider) {
        MemberIdentity identity = identityRepository
                .findByMemberIdAndProvider(memberId, provider)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        LoginMethodsResponse methods = getLoginMethods(memberId);
        if (!methods.hasPassword() && methods.linkedProviders().size() <= 1) {
            throw new BusinessException(ErrorCode.LAST_LOGIN_METHOD);
        }
        identityRepository.delete(identity);
    }

    @Transactional(readOnly = true)
    public LoginMethodsResponse getLoginMethods(Long memberId) {
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
        List<SocialProvider> providers = identityRepository.findByMemberId(memberId).stream()
                .map(MemberIdentity::getProvider)
                .sorted()
                .toList();
        return new LoginMethodsResponse(member.getPasswordHash() != null, providers);
    }
}
