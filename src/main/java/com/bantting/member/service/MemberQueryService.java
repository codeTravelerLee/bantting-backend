package com.bantting.member.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.member.dto.MemberActor;
import com.bantting.member.dto.MemberStatsView;
import com.bantting.member.dto.MemberSummary;
import com.bantting.member.dto.TwoFactorState;
import com.bantting.member.dto.PaymentMethodResponse;
import com.bantting.member.model.Member;
import com.bantting.member.model.MemberStats;
import com.bantting.member.repository.MemberBlockRepository;
import com.bantting.member.repository.MemberPaymentMethodRepository;
import com.bantting.member.repository.MemberRepository;
import com.bantting.member.repository.MemberStatsRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 다른 기능이 회원 정보를 물을 때의 창구. 엔티티 대신 DTO만 내보냄. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberQueryService {

    private final MemberRepository memberRepository;
    private final MemberStatsRepository statsRepository;
    private final MemberBlockRepository blockRepository;
    private final MemberPaymentMethodRepository paymentMethodRepository;
    private final Clock clock;

    /** 정지·재인증 기한을 통과한 회원만. 글쓰기·참여·채팅·후기 전에 부름. */
    public MemberActor requireCanAct(Long memberId) {
        Member member = get(memberId);
        Instant now = clock.instant();
        if (member.isSuspended(now)) {
            throw new BusinessException(ErrorCode.MEMBER_SUSPENDED);
        }
        if (member.isReverifyRequired(now)) {
            throw new BusinessException(ErrorCode.REVERIFY_REQUIRED);
        }
        int completed = statsRepository.findById(memberId).map(MemberStats::getCompletedCount).orElse(0);
        return new MemberActor(
                member.getId(), member.getPublicId(), member.getNickname(), member.getSchoolId(), member.getCampusId(),
                member.getGender(), completed);
    }

    /** 읽기 전용 화면(피드·상세)은 정지 중이어도 볼 수 있음. 학교·캠퍼스 정보만 필요함. */
    public MemberActor requireCanActOrRead(Long memberId) {
        Member member = get(memberId);
        return new MemberActor(
                member.getId(), member.getPublicId(), member.getNickname(), member.getSchoolId(), member.getCampusId(),
                member.getGender(), 0);
    }

    /** 탈퇴 회원은 @SQLRestriction 때문에 안 읽힘 → "탈퇴한 회원"으로 채움. */
    public Map<Long, MemberSummary> getSummaries(Collection<Long> ids) {
        Map<Long, MemberSummary> found = memberRepository.findByIdIn(Set.copyOf(ids)).stream()
                .collect(Collectors.toMap(Member::getId, MemberSummary::from));
        Map<Long, MemberSummary> result = new HashMap<>();
        for (Long id : ids) {
            result.put(id, found.getOrDefault(id, MemberSummary.WITHDRAWN));
        }
        return result;
    }

    public Map<Long, MemberStatsView> getStats(Collection<Long> ids) {
        return statsRepository.findByMemberIdIn(Set.copyOf(ids)).stream()
                .collect(Collectors.toMap(MemberStats::getMemberId, MemberQueryService::toView, (a, b) -> a, HashMap::new));
    }

    public Long getIdByPublicId(UUID publicId) {
        return memberRepository.findByPublicId(publicId).map(Member::getId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
    }

    public UUID getPublicId(Long memberId) {
        return get(memberId).getPublicId();
    }

    /** 내가 차단했거나 나를 차단한 사람들 */
    public Set<Long> getBlockedRelatedIds(Long memberId) {
        return new HashSet<>(blockRepository.findRelatedIds(memberId));
    }

    public boolean isBlockedEither(Long a, Long b) {
        return blockRepository.existsEither(a, b);
    }

    public List<PaymentMethodResponse> getPaymentMethods(Long memberId) {
        return paymentMethodRepository.findByMemberIdOrderByType(memberId).stream()
                .map(PaymentMethodResponse::from)
                .toList();
    }

    public String getSchoolEmail(Long memberId) {
        String email = get(memberId).getSchoolEmail();
        if (email == null) {
            throw new BusinessException(ErrorCode.MEMBER_NOT_FOUND);
        }
        return email;
    }

    public Map<Long, String> getEmails(Collection<Long> ids) {
        return memberRepository.findByIdIn(Set.copyOf(ids)).stream()
                .filter(m -> m.getSchoolEmail() != null)
                .collect(Collectors.toMap(Member::getId, Member::getSchoolEmail));
    }

    public Map<UUID, Long> getIdsByPublicIds(Collection<UUID> publicIds) {
        return publicIds.stream().distinct()
                .map(memberRepository::findByPublicId)
                .flatMap(java.util.Optional::stream)
                .collect(Collectors.toMap(Member::getPublicId, Member::getId, (a, b) -> a));
    }

    /** 2단계 인증이 켜져 있으면 시크릿 암호문, 꺼져 있으면 null */
    public byte @org.jspecify.annotations.Nullable [] getTwoFactorSecret(Long memberId) {
        Member member = get(memberId);
        return member.isTwoFactorEnabled() ? member.getTotpSecretEnc() : null;
    }

    public TwoFactorState getTwoFactorState(Long memberId) {
        Member member = get(memberId);
        return new TwoFactorState(member.isTwoFactorEnabled(), member.getTotpEnabledAt(), member.getRole().name());
    }

    static MemberStatsView toView(MemberStats s) {
        Double average = s.getReviewCount() == 0 ? null : Math.round(s.getRatingSum() * 10.0 / s.getReviewCount()) / 10.0;
        return new MemberStatsView(s.getCompletedCount(), s.getHostedCount(), s.getReviewCount(), average);
    }

    private Member get(Long memberId) {
        return memberRepository.findById(memberId).orElseThrow(() -> new BusinessException(ErrorCode.MEMBER_NOT_FOUND));
    }
}
