package com.bantting.admin.controller;

import com.bantting.admin.dto.TotpCodeRequest;
import com.bantting.admin.service.AdminAuthService;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.web.OffsetPage;
import com.bantting.moderation.dto.AdminReportResponse;
import com.bantting.moderation.dto.ResolveReportRequest;
import com.bantting.moderation.dto.SanctionRequest;
import com.bantting.moderation.dto.SanctionResponse;
import com.bantting.moderation.model.ReportStatus;
import com.bantting.moderation.service.ModerationService;
import com.bantting.post.service.PostCommandService;
import com.bantting.post.service.PostQueryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 관리자 API. 변경은 모두 감사 로그에 남김. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminAuthService adminAuthService;
    private final ModerationService moderationService;
    private final PostCommandService postCommandService;
    private final PostQueryService postQueryService;
    private final Clock clock;

    @PostMapping("/totp/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verify(
            @AuthenticationPrincipal MemberPrincipal principal, @Valid @RequestBody TotpCodeRequest request, HttpServletRequest http) {
        adminAuthService.verify(principal.memberId(), request.code());
        http.getSession().setAttribute(AdminAccessFilter.TOTP_VERIFIED_AT, clock.instant());
        adminAuthService.audit(principal.memberId(), "TOTP_VERIFIED", "MEMBER", principal.memberId(), null, http.getRemoteAddr());
    }

    @GetMapping("/reports")
    public OffsetPage<AdminReportResponse> reports(
            @RequestParam(defaultValue = "OPEN") ReportStatus status, @RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page) {
        return moderationService.reports(status, page, 30);
    }

    @PostMapping("/reports/{reportId}/resolve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resolve(
            @AuthenticationPrincipal MemberPrincipal principal, @PathVariable Long reportId,
            @Valid @RequestBody ResolveReportRequest request, HttpServletRequest http) {
        moderationService.resolve(principal.memberId(), reportId, request);
        adminAuthService.audit(principal.memberId(), "REPORT_RESOLVE", "REPORT", reportId,
                Map.of("accept", request.accept(), "hide", request.hideTarget(), "sanction", request.sanction()), http.getRemoteAddr());
    }

    @GetMapping("/members/{memberId}/sanctions")
    public List<SanctionResponse> sanctions(@PathVariable UUID memberId) {
        return moderationService.history(memberId);
    }

    @PostMapping("/members/{memberId}/sanctions")
    public SanctionResponse sanction(
            @AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID memberId,
            @Valid @RequestBody SanctionRequest request, HttpServletRequest http) {
        SanctionResponse result = moderationService.sanctionByPublicId(principal.memberId(), memberId, request.type(), request.reason());
        adminAuthService.audit(principal.memberId(), "SANCTION", "SANCTION", result.id(), Map.of("type", result.type().name()), http.getRemoteAddr());
        return result;
    }

    @PostMapping("/sanctions/{sanctionId}/revoke")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable Long sanctionId, HttpServletRequest http) {
        moderationService.revoke(sanctionId);
        adminAuthService.audit(principal.memberId(), "SANCTION_REVOKE", "SANCTION", sanctionId, null, http.getRemoteAddr());
    }

    @PostMapping("/posts/{postId}/hidden")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void hide(
            @AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId,
            @RequestParam boolean hidden, HttpServletRequest http) {
        Long id = postQueryService.access(postId, principal.memberId()).postId();
        postCommandService.setHidden(id, hidden);
        adminAuthService.audit(principal.memberId(), hidden ? "POST_HIDE" : "POST_UNHIDE", "POST", id, null, http.getRemoteAddr());
    }

    @GetMapping("/audit-logs")
    public OffsetPage<Map<String, Object>> auditLogs(@RequestParam(defaultValue = "0") @Min(0) @Max(10_000) int page) {
        return adminAuthService.auditLogs(page);
    }
}
