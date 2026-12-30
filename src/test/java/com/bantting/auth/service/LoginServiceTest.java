package com.bantting.auth.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.bantting.auth.dto.ClientInfo;
import com.bantting.auth.repository.LoginHistoryRepository;
import com.bantting.global.error.BusinessException;
import com.bantting.member.dto.LoginCandidate;
import com.bantting.member.service.MemberLoginService;
import com.bantting.school.dto.SchoolEmailDomainInfo;
import com.bantting.school.dto.SchoolSummary;
import com.bantting.school.service.SchoolService;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class LoginServiceTest {

    final SchoolService schoolService = mock(SchoolService.class);
    final MemberLoginService memberLoginService = mock(MemberLoginService.class);
    final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    final ClientInfo client = new ClientInfo("127.0.0.1", "test");
    LoginService loginService;

    @BeforeEach
    void setUp() throws Exception {
        given(passwordEncoder.encode(anyString())).willReturn("{argon2}dummy");
        given(schoolService.findByEmailDomain("skku.edu"))
                .willReturn(Optional.of(new SchoolEmailDomainInfo(new SchoolSummary(1L, "skku", "성대"), "skku")));
        loginService = new LoginService(
                schoolService,
                memberLoginService,
                passwordEncoder,
                mock(LoginRateLimiter.class),
                mock(LoginHistoryRepository.class),
                Clock.systemUTC());
    }

    @Test
    void 잠긴_계정은_비밀번호를_대조하지도_않는다() {
        given(memberLoginService.findCandidate(1L, "skku:hong")).willReturn(Optional.of(candidate(true, false)));

        assertThatThrownBy(() -> loginService.login("hong@skku.edu", "pw", client)).isInstanceOf(BusinessException.class);
        verify(passwordEncoder, never()).matches(anyString(), eq("{argon2}real"));
    }

    @Test
    void 없는_계정도_가짜_해시로_같은_시간을_쓴다() {
        given(memberLoginService.findCandidate(anyLong(), anyString())).willReturn(Optional.empty());

        assertThatThrownBy(() -> loginService.login("ghost@skku.edu", "pw", client)).isInstanceOf(BusinessException.class);
        verify(passwordEncoder).matches("pw", "{argon2}dummy");
    }

    @Test
    void 정지_여부는_비밀번호가_맞은_뒤에만_알려준다() {
        given(memberLoginService.findCandidate(1L, "skku:hong")).willReturn(Optional.of(candidate(false, true)));
        given(passwordEncoder.matches("wrong", "{argon2}real")).willReturn(false);

        assertThatThrownBy(() -> loginService.login("hong@skku.edu", "wrong", client))
                .extracting(e -> ((BusinessException) e).errorCode().name())
                .isEqualTo("LOGIN_FAILED");
        verify(memberLoginService).recordFailure(10L);
    }

    private static LoginCandidate candidate(boolean locked, boolean banned) {
        return new LoginCandidate(10L, UUID.randomUUID(), "USER", "{argon2}real", locked, banned, false);
    }
}
