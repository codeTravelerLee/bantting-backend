package com.bantting.member.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.security.SessionTerminator;
import com.bantting.member.dto.MemberResponse;
import com.bantting.member.dto.ProfileUpdateRequest;
import com.bantting.member.model.Member;
import com.bantting.member.model.WithdrawnMemberRetention;
import com.bantting.member.repository.MemberIdentityRepository;
import com.bantting.member.repository.MemberPaymentMethodRepository;
import com.bantting.member.repository.MemberRepository;
import com.bantting.member.repository.MemberStatsRepository;
import com.bantting.member.repository.WithdrawnMemberRetentionRepository;
import com.bantting.school.service.SchoolService;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberCommandService {

    private final MemberRepository memberRepository;
    private final MemberStatsRepository statsRepository;
    private final MemberIdentityRepository identityRepository;
    private final MemberPaymentMethodRepository paymentMethodRepository;
    private final WithdrawnMemberRetentionRepository retentionRepository;
    private final SchoolService schoolService;
    private final MemberLoginService memberLoginService;
    private final ObjectProvider<MemberGuards> guards;
    private final SessionTerminator sessionTerminator;
    private final Clock clock;

    @Transactional
    public MemberResponse updateProfile(Long memberId, ProfileUpdateRequest request) {
        Member member = get(memberId);
        Instant now = clock.instant();
        if (request.nickname() != null && !request.nickname().equals(member.getNickname())) {
            if (!member.canChangeNickname(now)) {
                throw new BusinessException(ErrorCode.NICKNAME_CHANGE_TOO_SOON);
            }
            if (memberRepository.existsBySchoolIdAndNickname(member.getSchoolId(), request.nickname())) {
                throw new BusinessException(ErrorCode.MEMBER_NICKNAME_DUPLICATED);
            }
            member.changeNickname(request.nickname(), now);
        }
        if (request.campusCode() != null) {
            member.changeCampus(schoolService.getCampusId(member.getSchoolId(), request.campusCode()));
        }
        try {
            memberRepository.saveAndFlush(member);
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(ErrorCode.MEMBER_NICKNAME_DUPLICATED);
        }
        return memberLoginService.getMe(memberId);
    }

    /** @param keepSessionId 지금 기기는 로그인 유지, 다른 기기는 모두 로그아웃 */
    @Transactional
    public void changePassword(Long memberId, String passwordHash, @Nullable String keepSessionId) {
        Member member = get(memberId);
        member.changePassword(passwordHash);
        sessionTerminator.terminateAll(member.getPublicId().toString(), keepSessionId);
    }

    @Transactional
    public void completeReverify(Long memberId) {
        get(memberId).reverify(clock.instant());
    }

    /** 탈퇴 (AU-19, BE-18). 진행 중인 반띵이 있으면 막음 — 먹튀 탈퇴 방지. */
    @Transactional
    public void withdraw(Long memberId, @Nullable String sanctionSummary, boolean rejoinBlocked) {
        MemberGuards guard = guards.getIfAvailable();
        if (guard != null && guard.hasActiveParticipation(memberId)) {
            throw new BusinessException(ErrorCode.MEMBER_HAS_ACTIVE_POSTS);
        }
        Member member = get(memberId);
        Instant now = clock.instant();
        String publicName = member.getPublicId().toString();
        retentionRepository.save(WithdrawnMemberRetention.of(
                member, member.getSchoolEmail(), member.getSchoolAccountKey(), sanctionSummary,
                rejoinBlocked || member.isSuspended(now), now));
        identityRepository.deleteAll(identityRepository.findByMemberId(memberId));
        paymentMethodRepository.deleteByMemberId(memberId);
        member.withdraw(now);
        sessionTerminator.terminateAll(publicName, null);
    }

    // ---- 다른 기능이 부르는 상태 변경 (DTO/ID만 받음) ----

    @Transactional
    public void recordCompleted(Collection<Long> memberIds, Long hostId) {
        Instant now = clock.instant();
        statsRepository.incrementCompleted(memberIds, now);
        statsRepository.incrementHosted(hostId, now);
    }

    @Transactional
    public void recordReview(Long revieweeId, int rating) {
        statsRepository.addReview(revieweeId, rating, clock.instant());
    }

    @Transactional
    public void suspendUntil(Long memberId, Instant until) {
        get(memberId).suspendUntil(until);
    }

    @Transactional
    public void ban(Long memberId) {
        Member member = get(memberId);
        member.ban();
        sessionTerminator.terminateAll(member.getPublicId().toString(), null);
    }

    @Transactional
    public void enableTwoFactor(Long memberId, byte[] encryptedSecret) {
        get(memberId).enableTwoFactor(encryptedSecret, clock.instant());
    }

    @Transactional
    public void disableTwoFactor(Long memberId) {
        get(memberId).disableTwoFactor();
    }

    @Transactional
    public void liftSanction(Long memberId) {
        get(memberId).liftSanction();
    }

    private Member get(Long memberId) {
        return memberRepository.findById(memberId).orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
    }
}
