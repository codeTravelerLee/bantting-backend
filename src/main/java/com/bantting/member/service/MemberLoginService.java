package com.bantting.member.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.member.dto.LoginCandidate;
import com.bantting.member.dto.MemberResponse;
import com.bantting.member.model.Member;
import com.bantting.member.repository.MemberRepository;
import com.bantting.school.service.SchoolService;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그인에 필요한 회원 데이터 읽기·쓰기. 비밀번호 대조(느린 Argon2)는 auth 기능이 트랜잭션 밖에서 함.
 * 그래서 메서드마다 짧은 트랜잭션: 읽기 → (트랜잭션 없이 대조) → 결과 기록.
 */
@Service
@RequiredArgsConstructor
public class MemberLoginService {

    private final MemberRepository memberRepository;
    private final SchoolService schoolService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Optional<LoginCandidate> findCandidate(Long schoolId, String schoolAccountKey) {
        Instant now = clock.instant();
        return memberRepository.findByAccountKey(schoolId, schoolAccountKey).map(m -> LoginCandidate.of(m, now));
    }

    @Transactional(readOnly = true)
    public LoginCandidate getCandidate(Long memberId) {
        return LoginCandidate.of(getMember(memberId), clock.instant());
    }

    @Transactional
    public void recordFailure(Long memberId) {
        Instant now = clock.instant();
        memberRepository.recordLoginFailure(
                memberId, Member.LOGIN_FAILURE_THRESHOLD, now.plus(Member.LOGIN_LOCK_DURATION), now);
    }

    /** @param upgradedHash 해시 파라미터가 바뀌었으면 새 해시, 아니면 null */
    @Transactional
    public void recordSuccess(Long memberId, @Nullable String upgradedHash) {
        memberRepository.recordLoginSuccess(memberId, upgradedHash, clock.instant());
    }

    @Transactional(readOnly = true)
    public MemberResponse getMe(Long memberId) {
        Member member = getMember(memberId);
        return MemberResponse.of(
                member, schoolService.describeCampus(member.getCampusId()), member.isReverifyRequired(clock.instant()));
    }

    private Member getMember(Long memberId) {
        return memberRepository
                .findById(memberId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
    }
}
