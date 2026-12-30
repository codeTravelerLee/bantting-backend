package com.bantting.member.controller;

import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.security.RecentAuthentication;
import com.bantting.member.dto.BlockedMemberResponse;
import com.bantting.member.dto.MemberResponse;
import com.bantting.member.dto.PaymentMethodRequest;
import com.bantting.member.dto.PaymentMethodResponse;
import com.bantting.member.dto.PaymentMethodSaveResponse;
import com.bantting.member.dto.ProfileUpdateRequest;
import com.bantting.member.dto.PublicProfileResponse;
import com.bantting.member.service.MemberCommandService;
import com.bantting.member.service.MemberProfileService;
import com.bantting.member.service.PaymentMethodService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class MyAccountController {

    private final MemberCommandService memberCommandService;
    private final PaymentMethodService paymentMethodService;
    private final MemberProfileService memberProfileService;
    private final RecentAuthentication recentAuthentication;

    @PatchMapping("/api/v1/me")
    public MemberResponse updateProfile(
            @AuthenticationPrincipal MemberPrincipal principal, @Valid @RequestBody ProfileUpdateRequest request) {
        return memberCommandService.updateProfile(principal.memberId(), request);
    }

    @GetMapping("/api/v1/me/payment-methods")
    public List<PaymentMethodResponse> paymentMethods(@AuthenticationPrincipal MemberPrincipal principal) {
        return paymentMethodService.list(principal.memberId());
    }

    /** 송금 수단은 돈이 오가는 곳이라 바꿀 때 재인증 (AU-15) */
    @PutMapping("/api/v1/me/payment-methods/{type}")
    public PaymentMethodSaveResponse savePaymentMethod(
            @AuthenticationPrincipal MemberPrincipal principal,
            @PathVariable String type,
            @Valid @RequestBody PaymentMethodRequest request,
            HttpSession session) {
        recentAuthentication.require(session);
        return paymentMethodService.save(principal.memberId(), type, request.value());
    }

    @DeleteMapping("/api/v1/me/payment-methods/{type}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePaymentMethod(
            @AuthenticationPrincipal MemberPrincipal principal, @PathVariable String type, HttpSession session) {
        recentAuthentication.require(session);
        paymentMethodService.delete(principal.memberId(), type);
    }

    @GetMapping("/api/v1/members/{publicId}")
    public PublicProfileResponse profile(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID publicId) {
        return memberProfileService.getProfile(principal.memberId(), publicId);
    }

    @GetMapping("/api/v1/me/blocks")
    public List<BlockedMemberResponse> blocks(@AuthenticationPrincipal MemberPrincipal principal) {
        return memberProfileService.listBlocked(principal.memberId());
    }

    @PutMapping("/api/v1/me/blocks/{publicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void block(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID publicId) {
        memberProfileService.block(principal.memberId(), publicId);
    }

    @DeleteMapping("/api/v1/me/blocks/{publicId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unblock(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID publicId) {
        memberProfileService.unblock(principal.memberId(), publicId);
    }
}
