package com.bantting.auth.controller;

import com.bantting.auth.dto.ClientInfo;
import com.bantting.auth.dto.LoginRequest;
import com.bantting.auth.dto.LoginStep;
import com.bantting.auth.dto.MfaChallengeResponse;
import com.bantting.auth.dto.PendingTwoFactor;
import com.bantting.auth.dto.ReauthenticateRequest;
import com.bantting.auth.dto.TwoFactorCodeRequest;
import com.bantting.auth.dto.TwoFactorLoginResponse;
import com.bantting.auth.model.LoginMethod;
import com.bantting.auth.service.LoginService;
import com.bantting.auth.service.TwoFactorLoginService;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.security.SessionLoginHandler;
import com.bantting.member.service.MemberLoginService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 로그아웃은 Spring Security의 LogoutFilter가 처리함 (POST /api/v1/auth/logout, SecurityConfig). */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final LoginService loginService;
    private final MemberLoginService memberLoginService;
    private final SessionLoginHandler sessionLoginHandler;
    private final TwoFactorLoginService twoFactorLoginService;

    /**
     * 200 + 내 정보: 로그인 끝. 202 + {mfaRequired:true}: 비밀번호는 맞았고 2단계 인증 코드가 필요함
     * (POST /login/mfa). 202에선 아직 로그인되지 않았음.
     */
    @PostMapping("/login")
    public ResponseEntity<Object> login(
            @Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
        LoginStep step = loginService.login(body.email(), body.password(), clientInfo(request));
        if (step.twoFactorRequired()) {
            twoFactorLoginService.begin(request, step.principal(), body.rememberMe(), LoginMethod.PASSWORD, "/");
            return ResponseEntity.status(HttpStatus.ACCEPTED).body(MfaChallengeResponse.REQUIRED);
        }
        sessionLoginHandler.login(step.principal(), body.rememberMe(), request, response);
        return ResponseEntity.ok(memberLoginService.getMe(step.principal().memberId()));
    }

    /** 로그인 2단계: 인증 앱 6자리 또는 복구 코드 */
    @PostMapping("/login/mfa")
    public TwoFactorLoginResponse loginMfa(
            @Valid @RequestBody TwoFactorCodeRequest body, HttpServletRequest request, HttpServletResponse response) {
        PendingTwoFactor done = twoFactorLoginService.complete(body.code(), request, response, clientInfo(request));
        return new TwoFactorLoginResponse(memberLoginService.getMe(done.principal().memberId()), done.returnTo());
    }

    /** 민감한 작업 직전에 부름. 성공하면 10분 동안 RecentAuthentication.require()를 통과함. */
    @PostMapping("/reauthenticate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reauthenticate(
            @AuthenticationPrincipal MemberPrincipal principal,
            @Valid @RequestBody ReauthenticateRequest body,
            HttpServletRequest request) {
        loginService.reauthenticate(principal.memberId(), body.password());
        sessionLoginHandler.markReauthenticated(request);
    }

    static ClientInfo clientInfo(HttpServletRequest request) {
        return new ClientInfo(request.getRemoteAddr(), request.getHeader("User-Agent"));
    }
}
