package com.bantting.auth.controller;

import com.bantting.auth.dto.EmailVerificationConfirmRequest;
import com.bantting.auth.dto.EmailVerificationConfirmResponse;
import com.bantting.auth.dto.EmailVerificationRequest;
import com.bantting.auth.dto.PendingSocialSignup;
import com.bantting.auth.model.SocialSessionAttributes;
import com.bantting.auth.dto.SignupRequest;
import com.bantting.auth.dto.SignupResult;
import com.bantting.auth.service.EmailVerificationService;
import com.bantting.auth.service.SignupService;
import com.bantting.global.security.SessionLoginHandler;
import com.bantting.member.dto.MemberResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import com.bantting.member.dto.SocialIdentity;
import java.time.Clock;
import org.jspecify.annotations.Nullable;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth/signup")
public class SignupController {

    private final EmailVerificationService emailVerificationService;
    private final SignupService signupService;
    private final SessionLoginHandler sessionLoginHandler;
    private final Clock clock;

    /** 202: 접수만 함. 가입 여부와 상관없이 같은 응답 (메일 내용만 다름). */
    @PostMapping("/email-verifications")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestCode(@Valid @RequestBody EmailVerificationRequest request) {
        emailVerificationService.sendSignupCode(request.email());
    }

    @PostMapping("/email-verifications/confirm")
    public EmailVerificationConfirmResponse confirmCode(@Valid @RequestBody EmailVerificationConfirmRequest request) {
        return emailVerificationService.confirmSignupCode(request.email(), request.code());
    }

    /** 가입하면 바로 로그인됨 (로그인 유지는 끔 — 브라우저를 닫으면 로그아웃). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResponse signUp(
            @Valid @RequestBody SignupRequest body, HttpServletRequest request, HttpServletResponse response) {
        SignupResult result = signupService.signUp(body, pendingSocial(request));
        sessionLoginHandler.login(result.principal(), false, request, response);
        request.getSession().removeAttribute(SocialSessionAttributes.PENDING_SIGNUP);
        return result.member();
    }

    private @Nullable SocialIdentity pendingSocial(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null
                && session.getAttribute(SocialSessionAttributes.PENDING_SIGNUP) instanceof PendingSocialSignup pending
                && pending.isValid(clock.instant())) {
            return pending.identity();
        }
        return null;
    }
}
