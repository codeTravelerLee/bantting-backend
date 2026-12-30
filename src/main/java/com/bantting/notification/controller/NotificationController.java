package com.bantting.notification.controller;

import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.web.CursorPage;
import com.bantting.notification.dto.NotificationResponse;
import com.bantting.notification.dto.NotificationSettingRequest;
import com.bantting.notification.dto.NotificationSettingResponse;
import com.bantting.notification.dto.UnreadCountResponse;
import com.bantting.notification.service.NotificationService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public CursorPage<NotificationResponse> list(
            @AuthenticationPrincipal MemberPrincipal principal, @RequestParam(required = false) @Nullable String cursor) {
        return notificationService.list(principal.memberId(), cursor, 30);
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unread(@AuthenticationPrincipal MemberPrincipal principal) {
        return notificationService.unread(principal.memberId());
    }

    @PutMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable Long id) {
        notificationService.markRead(principal.memberId(), id);
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll(@AuthenticationPrincipal MemberPrincipal principal) {
        notificationService.markAllRead(principal.memberId());
    }

    @GetMapping("/settings")
    public List<NotificationSettingResponse> settings(@AuthenticationPrincipal MemberPrincipal principal) {
        return notificationService.settings(principal.memberId());
    }

    @PutMapping("/settings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeSetting(
            @AuthenticationPrincipal MemberPrincipal principal, @Valid @RequestBody NotificationSettingRequest request) {
        notificationService.changeSetting(principal.memberId(), request.type(), request.enabled());
    }
}
