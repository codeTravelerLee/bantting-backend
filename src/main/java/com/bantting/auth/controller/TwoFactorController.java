package com.bantting.auth.controller;

import com.bantting.auth.dto.RecoveryCodesResponse;
import com.bantting.auth.dto.TwoFactorCodeRequest;
import com.bantting.auth.dto.TwoFactorSetupResponse;
import com.bantting.auth.dto.TwoFactorStatusResponse;
import com.bantting.auth.service.TwoFactorService;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.security.RecentAuthentication;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 설정 > 보안 > 2단계 인증. 켜기·끄기·복구 코드 재발급은 최근 10분 안에 비밀번호(또는 소셜)로 다시 확인한 세션만.
 * 세션을 잠깐 빌린 사람이 2단계 인증을 꺼 버리거나, 자기 인증 앱으로 바꿔 계정을 가로채지 못하게.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/me/2fa")
public class TwoFactorController {

    private final TwoFactorService twoFactorService;
    private final RecentAuthentication recentAuthentication;

    @GetMapping
    public TwoFactorStatusResponse status(@AuthenticationPrincipal MemberPrincipal principal) {
        return twoFactorService.status(principal.memberId());
    }

    /** QR 주소와 직접 입력용 키. 10분 안에 enable로 확인해야 켜짐. */
    @PostMapping("/setup")
    public TwoFactorSetupResponse setup(@AuthenticationPrincipal MemberPrincipal principal, HttpSession session) {
        recentAuthentication.require(session);
        return twoFactorService.setup(principal.memberId());
    }

    /** 인증 앱의 현재 코드로 확인하면 켜지고, 복구 코드 10개를 한 번만 돌려줌. */
    @PostMapping("/enable")
    public RecoveryCodesResponse enable(
            @AuthenticationPrincipal MemberPrincipal principal,
            @Valid @RequestBody TwoFactorCodeRequest body,
            HttpSession session) {
        recentAuthentication.require(session);
        return twoFactorService.enable(principal.memberId(), body.code());
    }

    @PostMapping("/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disable(
            @AuthenticationPrincipal MemberPrincipal principal,
            @Valid @RequestBody TwoFactorCodeRequest body,
            HttpSession session) {
        recentAuthentication.require(session);
        twoFactorService.disable(principal.memberId(), body.code());
    }

    @PostMapping("/recovery-codes")
    public RecoveryCodesResponse regenerate(@AuthenticationPrincipal MemberPrincipal principal, HttpSession session) {
        recentAuthentication.require(session);
        return twoFactorService.regenerateRecoveryCodes(principal.memberId());
    }
}
