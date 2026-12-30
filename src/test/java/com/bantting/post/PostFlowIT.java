package com.bantting.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bantting.support.IntegrationTest;
import com.bantting.support.MemberHelper;
import com.bantting.support.MemberHelper.TestMember;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 반띵 한 바퀴: 글쓰기 → 참여 → 마감(금액 스냅숏) → 송금·확인 → 완료 → 후기, 그리고 동시 참여·자동 숨김. */
@IntegrationTest
class PostFlowIT {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    MemberHelper members;

    @Test
    void 배달반띵_한_바퀴() throws Exception {
        TestMember host = members.create(true);
        TestMember a = members.create(false);
        TestMember b = members.create(false);
        Cookie hostC = members.login(mockMvc, host);
        Cookie aC = members.login(mockMvc, a);
        Cookie bC = members.login(mockMvc, b);

        String postId = createDelivery(hostC);
        call(post("/api/v1/posts/{id}/participation", postId), aC, "{\"amount\":12000}").andExpect(status().isNoContent());
        call(post("/api/v1/posts/{id}/participation", postId), bC, "{\"amount\":9000}").andExpect(status().isNoContent());

        // 채팅 탭: 참여하자마자 방이 생기고, 시스템 메시지(참여 알림)가 안 읽은 상태로 쌓임
        mockMvc.perform(get("/api/v1/chats").cookie(aC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].post.id").value(postId))
                .andExpect(jsonPath("$[0].lastMessage.type").value("SYSTEM"))
                .andExpect(jsonPath("$[0].unreadCount").isNumber());
        // 참여하지 않은 사람에겐 방이 없음
        Cookie outsiderC = members.login(mockMvc, members.create(false));
        mockMvc.perform(get("/api/v1/chats").cookie(outsiderC)).andExpect(jsonPath("$.length()").value(0));

        // 모집 중에는 송금 수단이 안 보임
        mockMvc.perform(get("/api/v1/posts/{id}", postId).cookie(aC))
                .andExpect(jsonPath("$.post.participantCount").value(3))
                .andExpect(jsonPath("$.post.currentAmount").value(31000))
                .andExpect(jsonPath("$.hostPaymentMethods.length()").value(0));

        call(post("/api/v1/posts/{id}/close", postId), hostC, null).andExpect(status().isNoContent());

        // 배달비 3000 / 3명 = 1000 → A는 13000을 냄. 마감 후 참여자에게만 송금 수단이 보임
        mockMvc.perform(get("/api/v1/posts/{id}", postId).cookie(aC))
                .andExpect(jsonPath("$.me.owedAmount").value(13000))
                .andExpect(jsonPath("$.hostPaymentMethods[0].type").value("KAKAOPAY"));

        call(put("/api/v1/posts/{id}/participation/sent", postId), aC, null).andExpect(status().isNoContent());

        // "보냈어요"는 자기 신고일 뿐 → 방장이 통장에서 못 찾으면 되돌림. 확인 전이라 완료도 불가
        call(post("/api/v1/posts/{id}/participants/{m}/not-received", postId, a.publicId()), hostC, null)
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/posts/{id}", postId).cookie(aC)).andExpect(jsonPath("$.me.paymentState").value("UNPAID"));
        // 송금 전 상태에선 "못 받았어요"를 또 누를 수 없음
        call(post("/api/v1/posts/{id}/participants/{m}/not-received", postId, a.publicId()), hostC, null)
                .andExpect(status().isConflict());
        // 참여자는 못 누름
        call(post("/api/v1/posts/{id}/participants/{m}/not-received", postId, b.publicId()), aC, null)
                .andExpect(status().isForbidden());
        call(put("/api/v1/posts/{id}/participation/sent", postId), aC, null).andExpect(status().isNoContent());
        call(put("/api/v1/posts/{id}/participants/{m}/confirmed", postId, a.publicId()), hostC, null).andExpect(status().isNoContent());

        // B가 아직 확인 안 됨 → 완료 불가 (선입금 확정)
        call(post("/api/v1/posts/{id}/complete", postId), hostC, null)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PAYMENT_NOT_ALL_CONFIRMED"));

        call(put("/api/v1/posts/{id}/participants/{m}/confirmed", postId, b.publicId()), hostC, null).andExpect(status().isNoContent());
        call(post("/api/v1/posts/{id}/complete", postId), hostC, null).andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/members/{id}", host.publicId()).cookie(aC))
                .andExpect(jsonPath("$.completedCount").value(1))
                .andExpect(jsonPath("$.hostedCount").value(1));

        String review = "{\"revieweeId\":\"%s\",\"rating\":5,\"comment\":\"빨라요\",\"tags\":[\"FAST_PAYMENT\"]}".formatted(host.publicId());
        call(post("/api/v1/posts/{id}/reviews", postId), aC, review).andExpect(status().isCreated());
        call(post("/api/v1/posts/{id}/reviews", postId), aC, review).andExpect(jsonPath("$.code").value("REVIEW_DUPLICATED"));
        mockMvc.perform(get("/api/v1/members/{id}", host.publicId()).cookie(bC)).andExpect(jsonPath("$.ratingAverage").value(5.0));

        // 채팅방에 시스템 메시지가 쌓였음 (참여·마감·완료 등)
        mockMvc.perform(get("/api/v1/posts/{id}/messages", postId).cookie(bC))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].type").value("SYSTEM"));
    }

    @Test
    void 마지막_한_자리에_동시에_참여하면_한_명만_된다() throws Exception {
        TestMember host = members.create(true);
        Cookie hostC = members.login(mockMvc, host);
        String body = """
                {"category":"SUBSCRIPTION","title":"유튜브 프리미엄","body":"","place":%s,"deadlineAt":"%s","paymentDueMinutes":120,
                 "details":{"serviceName":"YouTube","planName":"Family","monthlyPrice":20000,"slots":2},"hostEntry":{}}
                """.formatted(PLACE, Instant.now().plus(Duration.ofHours(2)));
        String postId = create(hostC, body);

        List<Cookie> joiners = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            joiners.add(members.login(mockMvc, members.create(false)));
        }
        CountDownLatch start = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(5);
        List<Future<Integer>> results = new ArrayList<>();
        for (Cookie c : joiners) {
            Callable<Integer> task = () -> {
                start.await();
                return call(post("/api/v1/posts/{id}/participation", postId), c, "{}").andReturn().getResponse().getStatus();
            };
            results.add(pool.submit(task));
        }
        start.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> f : results) {
            statuses.add(f.get());
        }
        pool.shutdown();

        assertThat(statuses).filteredOn(s -> s == 204).hasSize(1);
        assertThat(statuses).filteredOn(s -> s == 409).hasSize(4);
        mockMvc.perform(get("/api/v1/posts/{id}", postId).cookie(hostC)).andExpect(jsonPath("$.post.participantCount").value(2));
    }

    @Test
    void 서로_다른_세_명이_신고하면_피드에서_숨겨진다() throws Exception {
        TestMember host = members.create(true);
        Cookie hostC = members.login(mockMvc, host);
        String postId = createDelivery(hostC);

        for (int i = 0; i < 3; i++) {
            Cookie reporter = members.login(mockMvc, members.create(false));
            call(post("/api/v1/reports"), reporter, "{\"targetType\":\"POST\",\"targetId\":\"%s\",\"reason\":\"FRAUD\"}".formatted(postId))
                    .andExpect(status().isCreated());
        }
        Cookie viewer = members.login(mockMvc, members.create(false));
        mockMvc.perform(get("/api/v1/posts/{id}", postId).cookie(viewer)).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/posts/{id}", postId).cookie(hostC)).andExpect(jsonPath("$.hidden").value(true));
    }

    @Test
    void 송금_수단이_없으면_돈을_모으는_글을_쓸_수_없다() throws Exception {
        Cookie c = members.login(mockMvc, members.create(false));
        call(post("/api/v1/posts"), c, deliveryBody()).andExpect(jsonPath("$.code").value("POST_PAYMENT_METHOD_REQUIRED"));
    }

    static final String PLACE = "{\"name\":\"정문\",\"lat\":37.5874,\"lng\":126.993,\"source\":\"CUSTOM_PIN\"}";

    private String deliveryBody() {
        return """
                {"category":"DELIVERY","title":"치킨 반띵","body":"같이 시켜요","place":%s,"deadlineAt":"%s","paymentDueMinutes":30,
                 "details":{"storeName":"BBQ","minOrderAmount":20000,"deliveryFee":3000},"hostEntry":{"amount":10000}}
                """.formatted(PLACE, Instant.now().plus(Duration.ofHours(1)));
    }

    private String createDelivery(Cookie host) throws Exception {
        return create(host, deliveryBody());
    }

    private String create(Cookie host, String body) throws Exception {
        String response = call(post("/api/v1/posts"), host, body).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private org.springframework.test.web.servlet.ResultActions call(MockHttpServletRequestBuilder request, Cookie cookie, String body)
            throws Exception {
        request.with(csrf()).cookie(cookie);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mockMvc.perform(request);
    }
}
