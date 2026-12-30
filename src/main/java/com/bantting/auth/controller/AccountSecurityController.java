package com.bantting.auth.controller;

import com.bantting.auth.dto.CodeConfirmRequest;
import com.bantting.auth.dto.PasswordResetConfirmRequest;
import com.bantting.auth.dto.PasswordResetRequest;
import com.bantting.auth.service.AccountSecurityService;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.security.RecentAuthentication;
import com.bantting.member.dto.PasswordChangeRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AccountSecurityController {

    private final AccountSecurityService accountSecurityService;
    private final RecentAuthentication recentAuthentication;

    @PostMapping("/api/v1/auth/password-reset/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestReset(@Valid @RequestBody PasswordResetRequest request) {
        accountSecurityService.requestPasswordReset(request.email());
    }

    @PostMapping("/api/v1/auth/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmReset(@Valid @RequestBody PasswordResetConfirmRequest request) {
        accountSecurityService.confirmPasswordReset(request.email(), request.code(), request.newPassword());
    }

    @PutMapping("/api/v1/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            @AuthenticationPrincipal MemberPrincipal principal,
            @Valid @RequestBody PasswordChangeRequest request,
            HttpSession session) {
        recentAuthentication.require(session);
        accountSecurityService.changePassword(principal.memberId(), request.newPassword(), session.getId());
    }

    @PostMapping("/api/v1/me/reverify/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestReverify(@AuthenticationPrincipal MemberPrincipal principal) {
        accountSecurityService.requestReverify(principal.memberId());
    }

    @PostMapping("/api/v1/me/reverify/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmReverify(
            @AuthenticationPrincipal MemberPrincipal principal, @Valid @RequestBody CodeConfirmRequest request) {
        accountSecurityService.confirmReverify(principal.memberId(), request.code());
    }

    @DeleteMapping("/api/v1/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@AuthenticationPrincipal MemberPrincipal principal, HttpServletRequest request) {
        HttpSession session = request.getSession();
        recentAuthentication.require(session);
        accountSecurityService.withdraw(principal.memberId());
        SecurityContextHolder.clearContext();
        session.invalidate();
    }
}
