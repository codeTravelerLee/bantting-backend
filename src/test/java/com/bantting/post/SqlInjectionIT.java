package com.bantting.post;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bantting.support.IntegrationTest;
import com.bantting.support.MemberHelper;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 진짜 MySQL에 공격 문자열을 넣어 봄. 성공 조건: 에러(500) 없이 "글자 그대로" 다뤄지고, 다른 데이터가 새지 않음.
 */
@IntegrationTest
class SqlInjectionIT {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MemberHelper members;

    @ParameterizedTest
    @ValueSource(strings = {
        "zzq' OR '1'='1",
        "zzq'; DROP TABLE post; --",
        "zzq') UNION SELECT password_hash FROM member --",
        "zzq\\' OR 1=1 #",
        "+zzq -qzz *",
        "\"zzq\" @8",
    })
    void 검색어의_SQL과_검색_연산자는_글자로만_취급된다(String payload) throws Exception {
        Cookie c = members.login(mockMvc, members.create(true));
        // 미끼: 한글만 있어서 공격 문자열(영문·기호)과 겹치는 글자가 없음. 인젝션이 먹으면(OR 1=1 등) 이 글이 딸려 나옴
        String canary = "율전 마라탕 모집";
        create(c, canary);

        mockMvc.perform(get("/api/v1/posts/search").param("q", payload).cookie(c))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.title == '%s')]".formatted(canary)).isEmpty());
        // 테이블은 멀쩡함
        mockMvc.perform(get("/api/v1/posts").param("sort", "LATEST").cookie(c)).andExpect(status().isOk());
    }

    @Test
    void 공격_문자열로_쓴_제목은_그대로_저장되고_그대로_돌아온다() throws Exception {
        Cookie c = members.login(mockMvc, members.create(true));
        String title = "a'); DELETE FROM member; --";
        String id = create(c, title);

        mockMvc.perform(get("/api/v1/posts/{id}", id).cookie(c)).andExpect(jsonPath("$.post.title").value(title));
        mockMvc.perform(get("/api/v1/posts").param("sort", "LATEST").cookie(c))
                .andExpect(jsonPath("$.items[*].title", hasItem(title)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1 OR 1=1", "1; DROP TABLE post", "9223372036854775808", "abc"})
    void 조작된_커서는_400(String raw) throws Exception {
        Cookie c = members.login(mockMvc, members.create(true));
        String cursor = Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(get("/api/v1/posts").param("sort", "LATEST").param("cursor", cursor).cookie(c))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void enum_자리에_SQL을_넣으면_400() throws Exception {
        Cookie c = members.login(mockMvc, members.create(true));
        mockMvc.perform(get("/api/v1/posts").param("category", "DELIVERY' OR '1'='1").cookie(c))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/posts").param("sort", "id; DROP TABLE post").cookie(c))
                .andExpect(status().isBadRequest());
    }

    private String create(Cookie c, String title) throws Exception {
        String body = """
                {"category":"DELIVERY","title":%s,"body":"같이 시켜요","place":%s,"deadlineAt":"%s","paymentDueMinutes":30,
                 "details":{"storeName":"BBQ","minOrderAmount":20000,"deliveryFee":3000},"hostEntry":{"amount":10000}}
                """.formatted(json(title), PostFlowIT.PLACE, Instant.now().plus(Duration.ofHours(1)));
        String response = mockMvc.perform(post("/api/v1/posts").with(csrf()).cookie(c)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private static String json(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
