package com.bantting.member.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.id.UuidV7;
import com.bantting.member.dto.MemberRegistration;
import com.bantting.member.dto.MemberResponse;
import com.bantting.member.dto.RegisteredMember;
import com.bantting.member.model.Member;
import com.bantting.member.model.MemberIdentity;
import com.bantting.member.model.MemberStats;
import com.bantting.member.model.MemberTermsAgreement;
import com.bantting.member.model.Terms;
import com.bantting.member.model.TermsType;
import com.bantting.member.repository.MemberIdentityRepository;
import com.bantting.member.repository.MemberRepository;
import com.bantting.member.repository.MemberStatsRepository;
import com.bantting.member.repository.MemberTermsAgreementRepository;
import com.bantting.member.repository.WithdrawnMemberRetentionRepository;
import com.bantting.school.service.SchoolService;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberRegistrationService {

    private final MemberRepository memberRepository;
    private final MemberStatsRepository memberStatsRepository;
    private final MemberTermsAgreementRepository agreementRepository;
    private final MemberIdentityRepository identityRepository;
    private final WithdrawnMemberRetentionRepository retentionRepository;
    private final TermsService termsService;
    private final SchoolService schoolService;
    private final Clock clock;

    /** 같은 사람(계정 키)으로 이미 가입한 메일 주소. 다른 도메인 주소로 가입했을 수 있음. */
    @Transactional(readOnly = true)
    public Optional<String> findRegisteredEmail(Long schoolId, String schoolAccountKey) {
        return memberRepository.findSchoolEmailByAccountKey(schoolId, schoolAccountKey);
    }

    /** 회원, 통계 행, 약관 동의를 한 트랜잭션으로 만듦. 하나라도 실패하면 모두 취소됨. */
    @Transactional
    public RegisteredMember register(MemberRegistration command) {
        Instant now = clock.instant();
        Map<TermsType, Terms> current = termsService.currentTerms();
        validateAgreements(command, current.values());

        // 탈퇴 후 30일, 또는 제재 중 탈퇴한 사람은 같은 학번으로 다시 가입할 수 없음 (AU-19)
        boolean rejoinBlocked = retentionRepository
                .findBySchoolIdAndSchoolAccountKey(command.schoolId(), command.schoolAccountKey()).stream()
                .anyMatch(r -> r.blocksRejoin(now));
        if (rejoinBlocked) {
            throw new BusinessException(ErrorCode.REJOIN_NOT_ALLOWED);
        }

        // 빠른 실패용 사전 검사. 동시에 같은 값으로 가입하면 둘 다 통과할 수 있어서
        // 최종 방어는 DB 유니크 키임 (아래 catch).
        if (memberRepository.existsBySchoolIdAndSchoolAccountKey(command.schoolId(), command.schoolAccountKey())) {
            throw new BusinessException(ErrorCode.MEMBER_EMAIL_DUPLICATED);
        }
        if (memberRepository.existsBySchoolIdAndNickname(command.schoolId(), command.nickname())) {
            throw new BusinessException(ErrorCode.MEMBER_NICKNAME_DUPLICATED);
        }

        Member member = Member.signUp(
                UuidV7.generate(clock),
                command.schoolId(),
                command.campusId(),
                command.schoolEmail(),
                command.schoolAccountKey(),
                command.passwordHash(),
                command.nickname(),
                command.gender(),
                now);
        try {
            memberRepository.saveAndFlush(member); // flush해야 유니크 위반이 여기서 터짐
        } catch (DataIntegrityViolationException e) {
            throw translateDuplicate(e);
        }

        memberStatsRepository.save(MemberStats.empty(member.getId()));
        agreementRepository.saveAll(command.agreedTermsIds().stream()
                .map(termsId -> MemberTermsAgreement.agree(member.getId(), termsId, now))
                .toList());

        if (command.socialIdentity() != null) {
            try {
                identityRepository.saveAndFlush(MemberIdentity.link(
                        member.getId(), command.socialIdentity().provider(), command.socialIdentity().subject()));
            } catch (DataIntegrityViolationException e) {
                throw translateDuplicate(e);
            }
        }

        return new RegisteredMember(
                member.getId(),
                member.getPublicId(),
                member.getRole().name(),
                MemberResponse.of(member, schoolService.describeCampus(member.getCampusId()), false));
    }

    private static void validateAgreements(MemberRegistration command, Collection<Terms> current) {
        boolean allRequiredAgreed = current.stream()
                .filter(Terms::isRequired)
                .allMatch(t -> command.agreedTermsIds().contains(t.getId()));
        if (!allRequiredAgreed) {
            throw new BusinessException(ErrorCode.REQUIRED_TERMS_NOT_AGREED);
        }
        boolean onlyCurrentTerms = command.agreedTermsIds().stream()
                .allMatch(id -> current.stream().anyMatch(t -> t.getId().equals(id)));
        if (!onlyCurrentTerms) {
            throw new BusinessException(ErrorCode.REQUIRED_TERMS_NOT_AGREED, "약관이 바뀌었어요. 새로고침 후 다시 동의해 주세요.");
        }
        if (command.gender() != null) {
            boolean genderConsent = current.stream()
                    .filter(t -> t.getType() == TermsType.GENDER_OPTIONAL)
                    .anyMatch(t -> command.agreedTermsIds().contains(t.getId()));
            if (!genderConsent) {
                throw new BusinessException(ErrorCode.GENDER_CONSENT_REQUIRED);
            }
        }
    }

    private static BusinessException translateDuplicate(DataIntegrityViolationException e) {
        String message = String.valueOf(e.getMostSpecificCause().getMessage());
        if (message.contains("uk_member_identity_provider_subject")) {
            return new BusinessException(ErrorCode.SOCIAL_ALREADY_LINKED);
        }
        if (message.contains("uk_member_school_nickname")) {
            return new BusinessException(ErrorCode.MEMBER_NICKNAME_DUPLICATED);
        }
        if (message.contains("uk_member_school_account_key") || message.contains("uk_member_school_email")) {
            return new BusinessException(ErrorCode.MEMBER_EMAIL_DUPLICATED);
        }
        throw e;
    }
}
