package com.bantting.auth.controller;

import com.bantting.auth.dto.PendingSocialResponse;
import com.bantting.auth.dto.PendingSocialSignup;
import com.bantting.auth.dto.SocialLoginState;
import com.bantting.auth.model.SocialIntent;
import com.bantting.auth.model.SocialSessionAttributes;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.security.SocialProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.util.Locale;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 소셜 로그인 시작점. 프론트는 fetch가 아니라 브라우저 이동(window.location)으로 여기 옴.
 * 의도와 돌아갈 곳을 세션에 적고, Spring Security의 인가 엔드포인트로 보냄 → 제공자 로그인 화면.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/auth/oauth2")
public class SocialLoginController {

    /** 같은 사이트의 상대 경로만. "//evil.com"(프로토콜 상대 URL)이나 "https://..."는 막음 — 오픈 리다이렉트 방지. */
    private static final Pattern SAFE_RETURN_TO = Pattern.compile("^/(?![/\\\\])[A-Za-z0-9\\-._~/?=&%]*$");

    private final Clock clock;

    @GetMapping("/{provider}/start")
    public ResponseEntity<Void> start(
            @PathVariable String provider,
            @RequestParam(defaultValue = "login") String intent,
            @RequestParam(defaultValue = "/") String returnTo,
            @RequestParam(defaultValue = "true") boolean rememberMe,
            @AuthenticationPrincipal @Nullable MemberPrincipal principal,
            HttpServletRequest request) {
        SocialProvider socialProvider = SocialProvider.fromRegistrationId(provider);
        SocialIntent socialIntent = SocialIntent.valueOf(intent.toUpperCase(Locale.ROOT));
        String safeReturnTo = SAFE_RETURN_TO.matcher(returnTo).matches() ? returnTo : "/";

        // 연결·재인증은 로그인한 사람만. 브라우저 이동이라 401 JSON 대신 로그인 화면으로 보냄.
        if (socialIntent != SocialIntent.LOGIN && principal == null) {
            return redirect("/login");
        }

        request.getSession()
                .setAttribute(
                        SocialSessionAttributes.STATE,
                        new SocialLoginState(socialIntent, safeReturnTo, rememberMe, principal));
        return redirect("/api/v1/auth/oauth2/authorization/" + socialProvider.registrationId());
    }

    /** 가입 화면이 "구글 계정과 함께 가입 중"인지 물음. */
    @GetMapping("/pending")
    public ResponseEntity<PendingSocialResponse> pending(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null
                && session.getAttribute(SocialSessionAttributes.PENDING_SIGNUP) instanceof PendingSocialSignup pending
                && pending.isValid(clock.instant())) {
            return ResponseEntity.ok(new PendingSocialResponse(pending.identity().provider()));
        }
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<Void> redirect(String location) {
        return ResponseEntity.status(302).header("Location", location).build();
    }
}
