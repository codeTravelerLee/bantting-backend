package com.bantting.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bantting.global.mail.AppMailer;
import com.bantting.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.password.CompromisedPasswordChecker;
import org.springframework.security.authentication.password.CompromisedPasswordDecision;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** 실제 MySQL·Redis로 메일 인증 → 가입까지. 메일 발송과 HIBP만 가짜로 바꿈. */
@IntegrationTest
class SignupFlowIT {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    StringRedisTemplate redis;

    @Autowired
    JsonMapper jsonMapper;

    @MockitoBean
    AppMailer mailer;

    @MockitoBean
    CompromisedPasswordChecker compromisedPasswordChecker;

    String email;

    @BeforeEach
    void setUp() {
        // 테스트끼리 쿨다운이 겹치지 않게 매번 다른 메일 (test 학교 도메인: R__test_school.sql)
        email = "u" + UUID.randomUUID().toString().substring(0, 8) + "@test.bantting.kr";
        given(compromisedPasswordChecker.check(anyString())).willReturn(new CompromisedPasswordDecision(false));
    }

    @Test
    void 메일_인증부터_가입까지() throws Exception {
        String code = requestCode(email);

        String token = JsonPath.read(
                mockMvc.perform(post("/api/v1/auth/signup/email-verifications/confirm")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json(Map.of("email", email, "code", code))))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.schoolCode").value("test"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString(),
                "$.verificationToken");

        mockMvc.perform(post("/api/v1/auth/signup")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(signupBody(token, "닉" + email.substring(1, 7)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email));

        // 같은 메일로 다시 요청하면 응답은 같지만 "이미 가입됨" 메일이 감
        redis.delete(redis.keys("test:verify:cooldown:*"));
        mockMvc.perform(post("/api/v1/auth/signup/email-verifications")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email.toUpperCase()))))
                .andExpect(status().isAccepted());
        verify(mailer).send(eq(email), anyString(), eq("already-registered"), anyMap());
    }

    @Test
    void 다른_도메인이라도_아이디가_같으면_이미_가입된_계정이다() throws Exception {
        String id = email.substring(0, email.indexOf('@'));
        signUp(email, "닉" + id.substring(1, 7));

        // 같은 그룹의 다른 도메인, +태그 주소 모두 "이미 가입" 메일을 받음. 응답은 똑같이 202.
        for (String other : List.of(id + "@alt.test.bantting.kr", id + "+x@test.bantting.kr")) {
            redis.delete(redis.keys("test:verify:cooldown:*"));
            mockMvc.perform(post("/api/v1/auth/signup/email-verifications")
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(Map.of("email", other))))
                    .andExpect(status().isAccepted());
            verify(mailer)
                    .send(eq(other), anyString(), eq("already-registered"), eq(Map.of("maskedEmail", email.charAt(0) + "***@test.bantting.kr")));
        }
    }

    @Test
    void 쿨다운은_주소가_아니라_사람_단위다() throws Exception {
        String id = email.substring(0, email.indexOf('@'));
        requestCode(email);
        mockMvc.perform(post("/api/v1/auth/signup/email-verifications")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", id + "@alt.test.bantting.kr"))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("VERIFICATION_COOLDOWN"));
    }

    @Test
    void 다섯_번_틀리면_코드가_무효가_된다() throws Exception {
        requestCode(email);
        for (int i = 0; i < 5; i++) {
            confirm(email, "000000").andExpect(jsonPath("$.code").value("VERIFICATION_CODE_MISMATCH"));
        }
        confirm(email, "000000").andExpect(status().isTooManyRequests());
        confirm(email, "000000").andExpect(jsonPath("$.code").value("VERIFICATION_EXPIRED"));
    }

    @Test
    void 일분_안에_다시_보내면_거절한다() throws Exception {
        requestCode(email);
        mockMvc.perform(post("/api/v1/auth/signup/email-verifications")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email))))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("VERIFICATION_COOLDOWN"));
    }

    @Test
    void 지원하지_않는_도메인은_거절한다() throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup/email-verifications")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "someone@gmail.com"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SCHOOL_EMAIL_UNSUPPORTED"));
    }

    @Test
    void CSRF_토큰_없는_POST는_막힌다() throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup/email-verifications")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email))))
                .andExpect(status().isForbidden());
    }

    private void signUp(String email, String nickname) throws Exception {
        String code = requestCode(email);
        String token = JsonPath.read(
                confirm(email, code).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(),
                "$.verificationToken");
        mockMvc.perform(post("/api/v1/auth/signup")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(signupBody(token, nickname))))
                .andExpect(status().isCreated());
    }

    private String requestCode(String email) throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup/email-verifications")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email))))
                .andExpect(status().isAccepted());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> vars = ArgumentCaptor.forClass(Map.class);
        verify(mailer).send(eq(email), anyString(), eq("verification-code"), vars.capture());
        return (String) vars.getValue().get("code");
    }

    private ResultActions confirm(String email, String code) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/signup/email-verifications/confirm")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email, "code", code))));
    }

    private Map<String, Object> signupBody(String token, String nickname) throws Exception {
        List<Integer> required = JsonPath.read(
                mockMvc.perform(get("/api/v1/terms")).andReturn().getResponse().getContentAsString(),
                "$[?(@.required == true)].id");
        return Map.of(
                "verificationToken", token,
                "password", "correct horse battery",
                "nickname", nickname,
                "campusCode", "main",
                "agreedTermsIds", required);
    }

    private String json(Object value) {
        return jsonMapper.writeValueAsString(value);
    }
}
