package com.bantting.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bantting.global.security.otp.Totp;
import com.bantting.support.IntegrationTest;
import com.bantting.support.MemberHelper;
import com.bantting.support.MemberHelper.TestMember;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayOutputStream;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 2단계 인증: 켜기 → 로그인 2단계(인증 앱·복구 코드) → 재사용·무차별 대입 방지 → 끄기 */
@IntegrationTest
class TwoFactorFlowIT {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MemberHelper members;

    @Test
    void 켜고_로그인하고_끈다() throws Exception {
        TestMember m = members.create(false);
        Cookie c = members.login(mockMvc, m);

        // 켜기는 최근 재인증이 필요함 (세션을 잠깐 빌린 사람이 자기 인증 앱을 등록하지 못하게)
        call(post("/api/v1/me/2fa/setup"), c, null).andExpect(status().isForbidden());
        reauth(c);
        String setup = call(post("/api/v1/me/2fa/setup"), c, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.otpauthUri").value(org.hamcrest.Matchers.startsWith("otpauth://totp/")))
                .andReturn().getResponse().getContentAsString();
        byte[] secret = base32((String) JsonPath.read(setup, "$.manualKey"));

        call(post("/api/v1/me/2fa/enable"), c, code("000000")).andExpect(jsonPath("$.code").value("TWO_FACTOR_CODE_INVALID"));
        String enableCode = Totp.code(secret, Totp.step(now()));
        String enabled = call(post("/api/v1/me/2fa/enable"), c, code(enableCode)).andExpect(status().isOk())
                .andExpect(jsonPath("$.codes.length()").value(10))
                .andReturn().getResponse().getContentAsString();
        List<String> recovery = JsonPath.read(enabled, "$.codes");
        mockMvc.perform(get("/api/v1/me/2fa").cookie(c))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.recoveryCodesRemaining").value(10));
        logout(c);

        // 비밀번호만으로는 로그인되지 않음: 202 + 코드 대기. 이 세션은 아직 로그인 상태가 아님
        Cookie pending = sessionCookie(passwordLogin(m).andExpect(status().isAccepted()).andExpect(jsonPath("$.mfaRequired").value(true)));
        mockMvc.perform(get("/api/v1/me").cookie(pending)).andExpect(status().isUnauthorized());

        // 켤 때 쓴 코드는 다시 못 씀 (재사용 방지)
        call(post("/api/v1/auth/login/mfa"), pending, code(enableCode)).andExpect(jsonPath("$.code").value("TWO_FACTOR_CODE_INVALID"));
        // 다음 칸 코드(허용 범위 +30초)는 통과 → 진짜 로그인, 세션 ID도 바뀜
        ResultActions ok = call(post("/api/v1/auth/login/mfa"), pending, code(Totp.code(secret, Totp.step(now()) + 1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.me.id").value(m.publicId().toString()))
                .andExpect(jsonPath("$.returnTo").value("/"));
        Cookie loggedIn = sessionCookie(ok);
        assertThat(loggedIn.getValue()).isNotEqualTo(pending.getValue());
        mockMvc.perform(get("/api/v1/me").cookie(loggedIn)).andExpect(status().isOk());
        logout(loggedIn);

        // 휴대폰을 잃어버렸을 때: 복구 코드로 로그인. 한 번 쓴 복구 코드는 끝
        Cookie p2 = sessionCookie(passwordLogin(m));
        Cookie l2 = sessionCookie(call(post("/api/v1/auth/login/mfa"), p2, code(recovery.get(0).toLowerCase())).andExpect(status().isOk()));
        mockMvc.perform(get("/api/v1/me/2fa").cookie(l2)).andExpect(jsonPath("$.recoveryCodesRemaining").value(9));
        logout(l2);
        Cookie p3 = sessionCookie(passwordLogin(m));
        call(post("/api/v1/auth/login/mfa"), p3, code(recovery.get(0))).andExpect(jsonPath("$.code").value("TWO_FACTOR_CODE_INVALID"));
        Cookie l3 = sessionCookie(call(post("/api/v1/auth/login/mfa"), p3, code(recovery.get(1))).andExpect(status().isOk()));

        // 끄기: 재인증 + 현재 코드(또는 복구 코드)
        call(post("/api/v1/me/2fa/disable"), l3, code(recovery.get(2))).andExpect(status().isForbidden());
        reauth(l3);
        call(post("/api/v1/me/2fa/disable"), l3, code(recovery.get(2))).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/me/2fa").cookie(l3)).andExpect(jsonPath("$.enabled").value(false));
        passwordLogin(m).andExpect(status().isOk());
    }

    @Test
    void 코드를_다섯_번_틀리면_처음부터_다시() throws Exception {
        TestMember m = members.create(false);
        enable(m);
        Cookie pending = sessionCookie(passwordLogin(m));
        for (int i = 0; i < 4; i++) {
            call(post("/api/v1/auth/login/mfa"), pending, code("00000" + i)).andExpect(status().isBadRequest());
        }
        call(post("/api/v1/auth/login/mfa"), pending, code("000009")).andExpect(status().isTooManyRequests());
        call(post("/api/v1/auth/login/mfa"), pending, code("000008")).andExpect(jsonPath("$.code").value("MFA_LOGIN_EXPIRED"));
    }

    @Test
    void 코드_대기_없이_2단계만_보내면_거절() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login/mfa").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(code("123456")))
                .andExpect(jsonPath("$.code").value("MFA_LOGIN_EXPIRED"));
    }

    // ---- 도우미 ----

    private void enable(TestMember m) throws Exception {
        Cookie c = members.login(mockMvc, m);
        reauth(c);
        String setup = call(post("/api/v1/me/2fa/setup"), c, null).andReturn().getResponse().getContentAsString();
        byte[] secret = base32((String) JsonPath.read(setup, "$.manualKey"));
        call(post("/api/v1/me/2fa/enable"), c, code(Totp.code(secret, Totp.step(now())))).andExpect(status().isOk());
        logout(c);
    }

    private ResultActions passwordLogin(TestMember m) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\",\"rememberMe\":false}".formatted(m.email(), MemberHelper.PASSWORD)));
    }

    private void reauth(Cookie c) throws Exception {
        call(post("/api/v1/auth/reauthenticate"), c, "{\"password\":\"%s\"}".formatted(MemberHelper.PASSWORD))
                .andExpect(status().isNoContent());
    }

    private void logout(Cookie c) throws Exception {
        call(post("/api/v1/auth/logout"), c, null).andExpect(status().isNoContent());
    }

    private ResultActions call(MockHttpServletRequestBuilder request, Cookie cookie, String body) throws Exception {
        request.with(csrf()).cookie(cookie);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }

    private static String code(String value) {
        return "{\"code\":\"%s\"}".formatted(value);
    }

    private static long now() {
        return System.currentTimeMillis() / 1000;
    }

    private static Cookie sessionCookie(ResultActions actions) {
        MvcResult result = actions.andReturn();
        String header = result.getResponse().getHeaders("Set-Cookie").stream()
                .filter(h -> h.startsWith("BANTTING_SESSION="))
                .reduce((a, b) -> b)
                .orElseThrow();
        return new Cookie("BANTTING_SESSION", header.substring("BANTTING_SESSION=".length(), header.indexOf(';')));
    }

    /** "ABCD EFGH ..." → 바이트 (인증 앱이 하는 것과 같은 일) */
    private static byte[] base32(String key) {
        String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int buffer = 0;
        int bits = 0;
        for (char ch : key.replace(" ", "").toCharArray()) {
            buffer = (buffer << 5) | alphabet.indexOf(ch);
            bits += 5;
            if (bits >= 8) {
                out.write((buffer >> (bits - 8)) & 0xff);
                bits -= 8;
            }
        }
        return out.toByteArray();
    }
}
