package com.bantting.member.controller;

import com.bantting.global.security.MemberPrincipal;
import com.bantting.member.dto.MemberResponse;
import com.bantting.member.service.MemberLoginService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class MeController {

    private final MemberLoginService memberLoginService;

    /** 프론트가 "로그인했나?"를 묻는 곳. 401이면 로그아웃 상태임. */
    @GetMapping("/api/v1/me")
    public MemberResponse me(@AuthenticationPrincipal MemberPrincipal principal) {
        return memberLoginService.getMe(principal.memberId());
    }
}
