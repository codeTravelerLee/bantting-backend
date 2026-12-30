package com.bantting.auth.service;

import com.bantting.auth.model.SchoolEmail;
import com.bantting.auth.service.EmailCodeService.Purpose;
import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.member.dto.LoginCandidate;
import com.bantting.member.service.MemberCommandService;
import com.bantting.member.service.MemberLoginService;
import com.bantting.member.service.MemberQueryService;
import com.bantting.school.dto.SchoolEmailDomainInfo;
import com.bantting.school.service.SchoolService;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.password.CompromisedPasswordChecker;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** 비밀번호 재설정·변경, 학기 재인증, 탈퇴. */
@Service
@RequiredArgsConstructor
public class AccountSecurityService {

    private final SchoolService schoolService;
    private final MemberLoginService memberLoginService;
    private final MemberQueryService memberQueryService;
    private final MemberCommandService memberCommandService;
    private final EmailCodeService emailCodeService;
    private final PasswordEncoder passwordEncoder;
    private final CompromisedPasswordChecker compromisedPasswordChecker;

    /** 가입 여부를 드러내지 않으려고 계정이 없어도 조용히 끝냄 (응답은 항상 202). */
    public void requestPasswordReset(String rawEmail) {
        Optional<Resolved> resolved = resolve(rawEmail);
        if (resolved.isEmpty() || resolved.get().candidate().isEmpty()) {
            return;
        }
        emailCodeService.send(Purpose.RESET, resolved.get().subjectKey(), resolved.get().email().value());
    }

    public void confirmPasswordReset(String rawEmail, String code, String newPassword) {
        Resolved resolved = resolve(rawEmail).orElseThrow(() -> new BusinessException(ErrorCode.EMAIL_CODE_INVALID));
        LoginCandidate candidate = resolved.candidate().orElseThrow(() -> new BusinessException(ErrorCode.EMAIL_CODE_INVALID));
        emailCodeService.verify(Purpose.RESET, resolved.subjectKey(), code);
        // 재설정은 비밀번호를 잊은 상황이라 모든 기기를 로그아웃시키고 잠금도 풂
        memberCommandService.changePassword(candidate.memberId(), encodeChecked(newPassword), null);
    }

    /** 로그인 상태에서 변경 (컨트롤러에서 재인증 확인). 비밀번호가 없던 소셜 회원은 여기서 처음 설정함. */
    public void changePassword(Long memberId, String newPassword, @Nullable String currentSessionId) {
        memberCommandService.changePassword(memberId, encodeChecked(newPassword), currentSessionId);
    }

    public void requestReverify(Long memberId) {
        emailCodeService.send(Purpose.REVERIFY, "member:" + memberId, memberQueryService.getSchoolEmail(memberId));
    }

    public void confirmReverify(Long memberId, String code) {
        emailCodeService.verify(Purpose.REVERIFY, "member:" + memberId, code);
        memberCommandService.completeReverify(memberId);
    }

    public void withdraw(Long memberId) {
        memberCommandService.withdraw(memberId, null, false);
    }

    private String encodeChecked(String password) {
        if (compromisedPasswordChecker.check(password).isCompromised()) {
            throw new BusinessException(ErrorCode.PASSWORD_COMPROMISED);
        }
        return passwordEncoder.encode(password);
    }

    private Optional<Resolved> resolve(String rawEmail) {
        SchoolEmail email;
        try {
            email = SchoolEmail.of(rawEmail);
        } catch (BusinessException e) {
            return Optional.empty();
        }
        Optional<SchoolEmailDomainInfo> domain = schoolService.findByEmailDomain(email.domain());
        return domain.map(d -> {
            String key = email.accountKey(d.localPartGroup());
            return new Resolved(email, d.school().id() + ":" + key, memberLoginService.findCandidate(d.school().id(), key));
        });
    }

    private record Resolved(SchoolEmail email, String subjectKey, Optional<LoginCandidate> candidate) {}
}
