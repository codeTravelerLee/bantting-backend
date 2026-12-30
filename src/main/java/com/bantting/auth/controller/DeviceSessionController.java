package com.bantting.auth.controller;

import com.bantting.auth.dto.DeviceSessionResponse;
import com.bantting.auth.service.DeviceSessionService;
import com.bantting.global.security.MemberPrincipal;
import jakarta.servlet.http.HttpSession;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/me/sessions")
public class DeviceSessionController {

    private final DeviceSessionService deviceSessionService;

    @GetMapping
    public List<DeviceSessionResponse> list(@AuthenticationPrincipal MemberPrincipal principal, HttpSession session) {
        return deviceSessionService.list(principal, session.getId());
    }

    @DeleteMapping("/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable String sessionId) {
        deviceSessionService.revoke(principal, sessionId);
    }

    /** 이 기기만 남기고 모두 로그아웃 */
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revokeOthers(@AuthenticationPrincipal MemberPrincipal principal, HttpSession session) {
        deviceSessionService.revokeOthers(principal, session.getId());
    }
}
