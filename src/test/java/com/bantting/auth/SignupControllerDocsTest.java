package com.bantting.auth;

import static com.epages.restdocs.apispec.MockMvcRestDocumentationWrapper.document;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.post;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bantting.auth.controller.SignupController;
import com.bantting.auth.dto.EmailVerificationConfirmResponse;
import com.bantting.auth.service.EmailVerificationService;
import com.bantting.auth.service.SignupService;
import com.bantting.auth.dto.SignupResult;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.config.ClockConfig;
import com.bantting.global.security.SecurityConfig;
import com.bantting.global.security.SessionLoginHandler;
import com.bantting.member.model.MemberRole;
import com.bantting.school.dto.SchoolCampusSummary;
import com.bantting.member.dto.MemberResponse;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restdocs.test.autoconfigure.AutoConfigureRestDocs;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(SignupController.class)
@AutoConfigureRestDocs
@Import({SecurityConfig.class, ClockConfig.class})
class SignupControllerDocsTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    EmailVerificationService emailVerificationService;

    @MockitoBean
    SignupService signupService;

    @MockitoBean
    SessionLoginHandler sessionLoginHandler;

    @Test
    void 인증번호_요청() throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup/email-verifications")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student@skku.edu"}"""))
                .andExpect(status().isAccepted())
                .andDo(document(
                        "signup-email-verification-request",
                        requestFields(fieldWithPath("email").description("학교 메일"))));
    }

    @Test
    void 인증번호_확인() throws Exception {
        given(emailVerificationService.confirmSignupCode("student@skku.edu", "123456"))
                .willReturn(new EmailVerificationConfirmResponse("tok_abc", 1800, "skku", "성균관대학교"));

        mockMvc.perform(post("/api/v1/auth/signup/email-verifications/confirm")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student@skku.edu","code":"123456"}"""))
                .andExpect(status().isOk())
                .andDo(document(
                        "signup-email-verification-confirm",
                        requestFields(
                                fieldWithPath("email").description("학교 메일"),
                                fieldWithPath("code").description("메일로 받은 6자리")),
                        responseFields(
                                fieldWithPath("verificationToken").description("가입 요청에 쓸 일회용 토큰"),
                                fieldWithPath("expiresInSeconds").description("토큰 유효 시간(초)"),
                                fieldWithPath("schoolCode").description("캠퍼스 목록 조회용 학교 코드"),
                                fieldWithPath("schoolName").description("학교 이름"))));
    }

    @Test
    void 가입() throws Exception {
        UUID publicId = UUID.fromString("019a0000-0000-7000-8000-000000000001");
        given(signupService.signUp(any(), any()))
                .willReturn(new SignupResult(
                        new MemberPrincipal(1L, publicId, "USER"),
                        new MemberResponse(
                                publicId,
                                "반띵러",
                                "student@skku.edu",
                                MemberRole.USER,
                                new SchoolCampusSummary("skku", "성대", "hssc", "명륜"),
                                false)));

        mockMvc.perform(post("/api/v1/auth/signup")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationToken":"tok_abc","password":"correct horse battery",
                                 "nickname":"반띵러","campusCode":"hssc","gender":null,"agreedTermsIds":[1,2,3]}"""))
                .andExpect(status().isCreated())
                .andDo(document(
                        "signup",
                        requestFields(
                                fieldWithPath("verificationToken").description("인증번호 확인에서 받은 토큰"),
                                fieldWithPath("password")
                                        .type(JsonFieldType.STRING)
                                        .optional()
                                        .description("10~64자. 소셜로 시작한 가입이면 생략 가능"),
                                fieldWithPath("nickname").description("한글·영문·숫자·_ 2~12자, 학교 안에서 유일"),
                                fieldWithPath("campusCode").description("캠퍼스 코드"),
                                fieldWithPath("gender")
                                        .type(JsonFieldType.STRING)
                                        .optional()
                                        .description("MALE, FEMALE. 넣으려면 GENDER_OPTIONAL 약관 동의 필요"),
                                fieldWithPath("agreedTermsIds").description("동의한 약관 ID (필수 약관 모두 포함)")),
                        responseFields(MemberDocs.memberResponse())));
    }

    @Test
    void 형식이_틀리면_필드별_오류를_준다() throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"verificationToken":"t","password":"short","nickname":"a",
                                 "campusCode":"hssc","agreedTermsIds":[]}"""))
                .andExpect(status().isBadRequest());
    }
}
