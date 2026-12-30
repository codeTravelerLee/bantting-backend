package com.bantting.member.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.bantting.global.error.BusinessException;
import com.bantting.global.security.SocialProvider;
import com.bantting.member.dto.SocialIdentity;
import com.bantting.member.model.Member;
import com.bantting.member.model.MemberIdentity;
import com.bantting.member.repository.MemberIdentityRepository;
import com.bantting.member.repository.MemberRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MemberIdentityServiceTest {

    final MemberIdentityRepository identities = mock(MemberIdentityRepository.class);
    final MemberRepository members = mock(MemberRepository.class);
    final MemberIdentityService service = new MemberIdentityService(identities, members, Clock.systemUTC());
    final SocialIdentity kakao = new SocialIdentity(SocialProvider.KAKAO, "k-1");

    @Test
    void 비밀번호_없는_회원의_마지막_소셜은_해제할_수_없다() {
        given(members.findById(1L)).willReturn(Optional.of(member(null)));
        MemberIdentity only = MemberIdentity.link(1L, SocialProvider.KAKAO, "k-1");
        given(identities.findByMemberIdAndProvider(1L, SocialProvider.KAKAO)).willReturn(Optional.of(only));
        given(identities.findByMemberId(1L)).willReturn(List.of(only));

        assertThatThrownBy(() -> service.unlink(1L, SocialProvider.KAKAO)).isInstanceOf(BusinessException.class);
        verify(identities, never()).delete(any());
    }

    @Test
    void 비밀번호가_있으면_해제할_수_있다() {
        given(members.findById(1L)).willReturn(Optional.of(member("{argon2}x")));
        MemberIdentity only = MemberIdentity.link(1L, SocialProvider.KAKAO, "k-1");
        given(identities.findByMemberIdAndProvider(1L, SocialProvider.KAKAO)).willReturn(Optional.of(only));
        given(identities.findByMemberId(1L)).willReturn(List.of(only));

        service.unlink(1L, SocialProvider.KAKAO);
        verify(identities).delete(only);
    }

    @Test
    void 이미_내_계정에_연결된_걸_다시_연결하면_아무_일도_없다() {
        given(identities.findByProviderAndProviderSubject(SocialProvider.KAKAO, "k-1"))
                .willReturn(Optional.of(MemberIdentity.link(1L, SocialProvider.KAKAO, "k-1")));
        assertThatCode(() -> service.link(1L, kakao)).doesNotThrowAnyException();
        verify(identities, never()).saveAndFlush(any());
    }

    @Test
    void 남의_계정에_연결된_소셜은_연결할_수_없다() {
        given(identities.findByProviderAndProviderSubject(SocialProvider.KAKAO, "k-1"))
                .willReturn(Optional.of(MemberIdentity.link(2L, SocialProvider.KAKAO, "k-1")));
        assertThatThrownBy(() -> service.link(1L, kakao)).isInstanceOf(BusinessException.class);
    }

    private static Member member(String passwordHash) {
        return Member.signUp(UUID.randomUUID(), 1L, 1L, "a@skku.edu", "skku:a", passwordHash, "닉네임", null, Instant.now());
    }
}
