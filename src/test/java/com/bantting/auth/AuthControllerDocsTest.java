package com.bantting.auth;

import static com.epages.restdocs.apispec.MockMvcRestDocumentationWrapper.document;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.delete;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.get;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.post;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bantting.auth.controller.AuthController;
import com.bantting.auth.controller.DeviceSessionController;
import com.bantting.auth.dto.DeviceSessionResponse;
import com.bantting.auth.dto.LoginStep;
import com.bantting.auth.dto.PendingTwoFactor;
import com.bantting.auth.model.LoginMethod;
import com.bantting.auth.service.DeviceSessionService;
import com.bantting.auth.service.LoginService;
import com.bantting.auth.service.TwoFactorLoginService;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.security.RecentAuthentication;
import com.bantting.global.security.SecurityConfig;
import com.bantting.global.security.SessionLoginHandler;
import com.bantting.global.security.SocialProvider;
import com.bantting.member.controller.LoginMethodController;
import com.bantting.member.controller.MeController;
import com.bantting.member.dto.LoginMethodsResponse;
import com.bantting.member.dto.MemberResponse;
import com.bantting.member.model.MemberRole;
import com.bantting.member.service.MemberIdentityService;
import com.bantting.member.service.MemberLoginService;
import com.bantting.school.dto.SchoolCampusSummary;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restdocs.test.autoconfigure.AutoConfigureRestDocs;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({AuthController.class, DeviceSessionController.class, MeController.class, LoginMethodController.class})
@AutoConfigureRestDocs
@Import(SecurityConfig.class)
class AuthControllerDocsTest {

    static final UUID PUBLIC_ID = UUID.fromString("019a0000-0000-7000-8000-000000000001");
    static final MemberPrincipal PRINCIPAL = new MemberPrincipal(1L, PUBLIC_ID, "USER");
    static final MemberResponse ME = new MemberResponse(
            PUBLIC_ID, "반띵러", "student@skku.edu", MemberRole.USER, new SchoolCampusSummary("skku", "성대", "hssc", "명륜"), false);

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    LoginService loginService;

    @MockitoBean
    MemberLoginService memberLoginService;

    @MockitoBean
    SessionLoginHandler sessionLoginHandler;

    @MockitoBean
    DeviceSessionService deviceSessionService;

    @MockitoBean
    MemberIdentityService memberIdentityService;

    @MockitoBean
    RecentAuthentication recentAuthentication;

    @MockitoBean
    TwoFactorLoginService twoFactorLoginService;

    static Authentication loggedIn() {
        return UsernamePasswordAuthenticationToken.authenticated(PRINCIPAL, null, PRINCIPAL.authorities());
    }

    @Test
    void 로그인() throws Exception {
        given(loginService.login(eq("student@skku.edu"), anyString(), any())).willReturn(new LoginStep(PRINCIPAL, false));
        given(memberLoginService.getMe(1L)).willReturn(ME);

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student@skku.edu","password":"correct horse battery","rememberMe":true}"""))
                .andExpect(status().isOk())
                .andDo(document(
                        "auth-login",
                        requestFields(
                                fieldWithPath("email").description("학교 메일 (같은 아이디면 어느 도메인이든)"),
                                fieldWithPath("password").description("비밀번호"),
                                fieldWithPath("rememberMe").description("true면 30일 로그인 유지")),
                        responseFields(MemberDocs.memberResponse())));
    }

    @Test
    void 로그인_2단계_인증_필요() throws Exception {
        given(loginService.login(eq("student@skku.edu"), anyString(), any())).willReturn(new LoginStep(PRINCIPAL, true));

        mockMvc.perform(post("/api/v1/auth/login")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student@skku.edu","password":"correct horse battery","rememberMe":false}"""))
                .andExpect(status().isAccepted())
                .andDo(document(
                        "auth-login-mfa-required",
                        responseFields(fieldWithPath("mfaRequired").description("true: POST /api/v1/auth/login/mfa로 코드를 보내야 로그인된다"))));
        verify(sessionLoginHandler, never()).login(any(), anyBoolean(), any(), any());
    }

    @Test
    void 로그인_2단계_코드() throws Exception {
        given(twoFactorLoginService.complete(eq("123456"), any(), any(), any()))
                .willReturn(new PendingTwoFactor(PRINCIPAL, false, LoginMethod.PASSWORD, "/", Instant.now(), 0));
        given(memberLoginService.getMe(1L)).willReturn(ME);

        mockMvc.perform(post("/api/v1/auth/login/mfa")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"123456\"}"))
                .andExpect(status().isOk())
                .andDo(document(
                        "auth-login-mfa",
                        requestFields(fieldWithPath("code").description("인증 앱 6자리, 또는 복구 코드(ABCDE-FGHJK)")),
                        responseFields(MemberDocs.memberResponse("me."))
                                .and(fieldWithPath("returnTo").description("로그인 후 갈 화면"))));
    }

    @Test
    void 내_정보() throws Exception {
        given(memberLoginService.getMe(1L)).willReturn(ME);
        mockMvc.perform(get("/api/v1/me").with(authentication(loggedIn())))
                .andExpect(status().isOk())
                .andDo(document("me", responseFields(MemberDocs.memberResponse())));
    }

    @Test
    void 로그인_안_했으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void 재인증() throws Exception {
        mockMvc.perform(post("/api/v1/auth/reauthenticate")
                        .with(authentication(loggedIn()))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"password":"correct horse battery"}"""))
                .andExpect(status().isNoContent())
                .andDo(document("auth-reauthenticate", requestFields(fieldWithPath("password").description("비밀번호"))));
    }

    @Test
    void 로그인된_기기_목록() throws Exception {
        given(deviceSessionService.list(eq(PRINCIPAL), anyString()))
                .willReturn(List.of(new DeviceSessionResponse(
                        "3f1a...", "Mozilla/5.0 (iPhone)", "203.0.113.7",
                        Instant.parse("2026-12-01T09:00:00Z"), Instant.parse("2026-12-04T10:00:00Z"), true)));

        mockMvc.perform(get("/api/v1/me/sessions").with(authentication(loggedIn())))
                .andExpect(status().isOk())
                .andDo(document(
                        "me-sessions",
                        responseFields(
                                fieldWithPath("[].id").description("기기 핸들 (세션 ID 아님)"),
                                fieldWithPath("[].userAgent").description("브라우저 정보"),
                                fieldWithPath("[].ip").description("로그인한 IP"),
                                fieldWithPath("[].loginAt").description("로그인 시각"),
                                fieldWithPath("[].lastAccessedAt").description("마지막 사용 시각"),
                                fieldWithPath("[].current").description("지금 이 기기인지"))));
    }

    @Test
    void 기기_로그아웃() throws Exception {
        mockMvc.perform(delete("/api/v1/me/sessions/{sessionId}", "3f1a")
                        .with(authentication(loggedIn()))
                        .with(csrf()))
                .andExpect(status().isNoContent())
                .andDo(document("me-sessions-revoke"));
    }

    @Test
    void 다른_기기_모두_로그아웃() throws Exception {
        mockMvc.perform(delete("/api/v1/me/sessions").with(authentication(loggedIn())).with(csrf()))
                .andExpect(status().isNoContent())
                .andDo(document("me-sessions-revoke-others"));
    }

    @Test
    void 로그인_방법() throws Exception {
        given(memberIdentityService.getLoginMethods(1L))
                .willReturn(new LoginMethodsResponse(true, List.of(SocialProvider.KAKAO)));

        mockMvc.perform(get("/api/v1/me/login-methods").with(authentication(loggedIn())))
                .andExpect(status().isOk())
                .andDo(document(
                        "me-login-methods",
                        responseFields(
                                fieldWithPath("hasPassword").description("비밀번호 로그인 가능 여부"),
                                fieldWithPath("linkedProviders").description("연결된 소셜 (GOOGLE, KAKAO)"))));
    }

    @Test
    void 소셜_연결_해제() throws Exception {
        mockMvc.perform(delete("/api/v1/me/login-methods/{provider}", "kakao")
                        .with(authentication(loggedIn()))
                        .with(csrf()))
                .andExpect(status().isNoContent())
                .andDo(document("me-login-methods-unlink"));
    }
}
