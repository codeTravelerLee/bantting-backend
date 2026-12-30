package com.bantting.member.controller;

import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.security.RecentAuthentication;
import com.bantting.global.security.SocialProvider;
import com.bantting.member.dto.LoginMethodsResponse;
import com.bantting.member.service.MemberIdentityService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 연결은 브라우저 리다이렉트가 필요해서 auth의 /api/v1/auth/oauth2/{provider}/start?intent=link 로 함. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/me/login-methods")
public class LoginMethodController {

    private final MemberIdentityService memberIdentityService;
    private final RecentAuthentication recentAuthentication;

    @GetMapping
    public LoginMethodsResponse get(@AuthenticationPrincipal MemberPrincipal principal) {
        return memberIdentityService.getLoginMethods(principal.memberId());
    }

    /** 로그인 수단을 지우는 건 민감한 작업 → 10분 내 재인증 필요 */
    @DeleteMapping("/{provider}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(
            @AuthenticationPrincipal MemberPrincipal principal, @PathVariable String provider, HttpSession session) {
        recentAuthentication.require(session);
        memberIdentityService.unlink(principal.memberId(), SocialProvider.fromRegistrationId(provider));
    }
}
