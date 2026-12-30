package com.bantting.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bantting.global.id.UuidV7;
import com.bantting.member.model.Member;
import com.bantting.member.repository.MemberRepository;
import com.bantting.school.service.SchoolService;
import com.bantting.support.IntegrationTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** 실제 MySQL·Redis 세션으로 로그인 → /me → 잠금 → 로그아웃 → 기기 목록까지. */
@IntegrationTest
class LoginFlowIT {

    static final String PASSWORD = "correct horse battery";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JsonMapper jsonMapper;

    @Autowired
    MemberRepository memberRepository;

    @Autowired
    SchoolService schoolService;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    Clock clock;

    String id;
    String email;

    @BeforeEach
    void createMember() {
        id = "u" + UUID.randomUUID().toString().substring(0, 8);
        email = id + "@test.bantting.kr";
        var domain = schoolService.findByEmailDomain("test.bantting.kr").orElseThrow();
        Long schoolId = domain.school().id();
        memberRepository.save(Member.signUp(
                UuidV7.generate(clock),
                schoolId,
                schoolService.getCampusId(schoolId, "main"),
                email,
                "test:" + id,
                passwordEncoder.encode(PASSWORD),
                "닉" + id.substring(1, 7),
                null,
                clock.instant()));
    }

    @Test
    void 로그인하면_세션으로_내_정보를_볼_수_있다() throws Exception {
        Cookie session = sessionCookie(login(email, PASSWORD, false).andExpect(status().isOk()));

        mockMvc.perform(get("/api/v1/me").cookie(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.school.campusCode").value("main"));
    }

    @Test
    void 같은_아이디면_다른_도메인_주소로도_로그인된다() throws Exception {
        login(id + "@alt.test.bantting.kr", PASSWORD, false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void 로그인_유지를_켜면_쿠키가_30일_유지된다() throws Exception {
        MvcResult result = login(email, PASSWORD, true).andReturn();
        assertThat(setCookie(result)).contains("Max-Age=2592000");

        MvcResult browserOnly = login(email, PASSWORD, false).andReturn();
        assertThat(setCookie(browserOnly)).doesNotContain("Max-Age");
    }

    @Test
    void 다섯_번_틀리면_맞는_비밀번호도_15분간_막힌다() throws Exception {
        for (int i = 0; i < 5; i++) {
            login(email, "wrong password!!", false).andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
        }
        login(email, PASSWORD, false).andExpect(status().isLocked()).andExpect(jsonPath("$.code").value("LOGIN_LOCKED"));

        // MySQL SET 평가 순서 함정 확인: 잠글 때 횟수는 0으로 돌아가 있어야 함
        Member member = memberRepository.findByAccountKey(memberSchoolId(), "test:" + id).orElseThrow();
        assertThat(member.getFailedLoginCount()).isZero();
        assertThat(member.getLockedUntil()).isNotNull();
    }

    @Test
    void 없는_계정과_틀린_비밀번호는_같은_오류다() throws Exception {
        login("nobody" + id + "@test.bantting.kr", PASSWORD, false)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
    }

    @Test
    void 로그아웃하면_세션이_사라진다() throws Exception {
        Cookie session = sessionCookie(login(email, PASSWORD, false));
        mockMvc.perform(post("/api/v1/auth/logout").with(csrf()).cookie(session)).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/me").cookie(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void 다른_기기를_원격으로_로그아웃한다() throws Exception {
        Cookie phone = sessionCookie(login(email, PASSWORD, false));
        Cookie laptop = sessionCookie(login(email, PASSWORD, false));

        String body = mockMvc.perform(get("/api/v1/me/sessions").cookie(laptop))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].current").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String phoneHandle = JsonPath.read(body, "$[1].id");

        mockMvc.perform(delete("/api/v1/me/sessions/{id}", phoneHandle).with(csrf()).cookie(laptop))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/me").cookie(phone)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/me").cookie(laptop)).andExpect(status().isOk());
    }

    @Test
    void 재인증_비밀번호가_틀리면_401이_아니라_400이다() throws Exception {
        Cookie session = sessionCookie(login(email, PASSWORD, false));
        mockMvc.perform(post("/api/v1/auth/reauthenticate")
                        .with(csrf())
                        .cookie(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("password", "nope nope nope"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REAUTH_PASSWORD_MISMATCH"));
    }

    private ResultActions login(String email, String password, boolean rememberMe) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                .with(csrf())
                .header("User-Agent", "LoginFlowIT")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("email", email, "password", password, "rememberMe", rememberMe))));
    }

    private Long memberSchoolId() {
        return schoolService.findByEmailDomain("test.bantting.kr").orElseThrow().school().id();
    }

    /** Spring Session은 Set-Cookie 헤더를 직접 씀 (response.addCookie가 아님). */
    private static String setCookie(MvcResult result) {
        return result.getResponse().getHeaders("Set-Cookie").stream()
                .filter(h -> h.startsWith("BANTTING_SESSION="))
                .reduce((first, last) -> last)
                .orElseThrow();
    }

    private static Cookie sessionCookie(ResultActions actions) {
        String header = setCookie(actions.andReturn());
        return new Cookie("BANTTING_SESSION", header.substring("BANTTING_SESSION=".length(), header.indexOf(';')));
    }

    private String json(Object value) {
        return jsonMapper.writeValueAsString(value);
    }
}
