package com.bantting.auth.service;

import com.bantting.auth.dto.SignupRequest;
import com.bantting.auth.dto.SignupResult;
import com.bantting.auth.model.SchoolEmail;
import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.member.dto.MemberRegistration;
import com.bantting.member.dto.RegisteredMember;
import com.bantting.member.service.MemberRegistrationService;
import com.bantting.school.dto.SchoolEmailDomainInfo;
import com.bantting.school.dto.SchoolSummary;
import com.bantting.school.service.SchoolService;
import lombok.RequiredArgsConstructor;
import com.bantting.member.dto.SocialIdentity;
import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.password.CompromisedPasswordChecker;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 가입 흐름을 조율함. 트랜잭션은 회원 생성(member 기능) 안에서만 열림 —
 * 외부 API(유출 비밀번호 검사)와 느린 해시 계산을 트랜잭션·DB 커넥션 밖에서 하려고.
 */
@Service
@RequiredArgsConstructor
public class SignupService {

    private final EmailVerificationService emailVerificationService;
    private final MemberRegistrationService memberRegistrationService;
    private final SchoolService schoolService;
    private final PasswordEncoder passwordEncoder;
    private final CompromisedPasswordChecker compromisedPasswordChecker;

    /**
     * @param pendingSocial 소셜 로그인에서 넘어온 가입이면 그 소셜 계정 (함께 연결됨)
     */
    public SignupResult signUp(SignupRequest request, @Nullable SocialIdentity pendingSocial) {
        if (request.password() == null && pendingSocial == null) {
            throw new BusinessException(ErrorCode.PASSWORD_REQUIRED);
        }
        SchoolEmail email = emailVerificationService.peekSignupToken(request.verificationToken());
        SchoolEmailDomainInfo domain = emailVerificationService.requireSchool(email);
        SchoolSummary school = domain.school();
        Long campusId = schoolService.getCampusId(school.id(), request.campusCode());

        // k-익명성: 비밀번호 SHA-1의 앞 5자만 HIBP로 보냄. API가 죽어 있으면 통과시킴(가입을 막지 않음).
        String password = request.password();
        if (password != null && compromisedPasswordChecker.check(password).isCompromised()) {
            throw new BusinessException(ErrorCode.PASSWORD_COMPROMISED);
        }

        RegisteredMember member = memberRegistrationService.register(new MemberRegistration(
                school.id(),
                campusId,
                email.value(),
                email.accountKey(domain.localPartGroup()),
                password != null ? passwordEncoder.encode(password) : null,
                request.nickname(),
                request.gender(),
                request.agreedTermsIds(),
                pendingSocial));

        // 가입이 커밋된 뒤에 토큰을 지움. 닉네임 중복 등으로 실패하면 메일 인증을 다시 안 해도 됨.
        emailVerificationService.consumeSignupToken(request.verificationToken());
        return new SignupResult(
                new MemberPrincipal(member.memberId(), member.publicId(), member.role()), member.response());
    }
}
