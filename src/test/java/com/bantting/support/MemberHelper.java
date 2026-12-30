package com.bantting.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.bantting.global.id.UuidV7;
import com.bantting.member.model.Member;
import com.bantting.member.model.MemberPaymentMethod;
import com.bantting.member.model.MemberStats;
import com.bantting.member.model.PaymentMethodType;
import com.bantting.member.repository.MemberPaymentMethodRepository;
import com.bantting.member.repository.MemberRepository;
import com.bantting.member.repository.MemberStatsRepository;
import com.bantting.school.service.SchoolService;
import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** 통합 테스트용: 테스트 학교에 회원을 바로 만들고 로그인 세션 쿠키를 돌려줌. */
@Component
public class MemberHelper {

    public static final String PASSWORD = "correct horse battery";

    private final MemberRepository memberRepository;
    private final MemberStatsRepository statsRepository;
    private final MemberPaymentMethodRepository paymentMethodRepository;
    private final SchoolService schoolService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public MemberHelper(MemberRepository memberRepository, MemberStatsRepository statsRepository,
            MemberPaymentMethodRepository paymentMethodRepository, SchoolService schoolService, PasswordEncoder passwordEncoder,
            Clock clock) {
        this.memberRepository = memberRepository;
        this.statsRepository = statsRepository;
        this.paymentMethodRepository = paymentMethodRepository;
        this.schoolService = schoolService;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    public record TestMember(Long id, UUID publicId, String email) {}

    public TestMember create(boolean withPaymentMethod) {
        String id = "u" + UUID.randomUUID().toString().substring(0, 8);
        Long schoolId = schoolService.findByEmailDomain("test.bantting.kr").orElseThrow().school().id();
        Member member = memberRepository.save(Member.signUp(UuidV7.generate(clock), schoolId,
                schoolService.getCampusId(schoolId, "main"), id + "@test.bantting.kr", "test:" + id,
                passwordEncoder.encode(PASSWORD), "n" + id.substring(1, 9), null, clock.instant()));
        statsRepository.save(MemberStats.empty(member.getId()));
        if (withPaymentMethod) {
            paymentMethodRepository.save(MemberPaymentMethod.register(member.getId(), PaymentMethodType.KAKAOPAY,
                    "https://qr.kakaopay.com/Ej" + id.substring(1), clock.instant()));
        }
        return new TestMember(member.getId(), member.getPublicId(), member.getSchoolEmail());
    }

    public Cookie login(MockMvc mockMvc, TestMember member) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\",\"rememberMe\":false}".formatted(member.email(), PASSWORD)))
                .andReturn();
        String header = result.getResponse().getHeaders("Set-Cookie").stream()
                .filter(h -> h.startsWith("BANTTING_SESSION=")).reduce((a, b) -> b).orElseThrow();
        return new Cookie("BANTTING_SESSION", header.substring("BANTTING_SESSION=".length(), header.indexOf(';')));
    }
}
