package com.bantting.member.repository;

import com.bantting.global.security.SocialProvider;
import com.bantting.member.model.MemberIdentity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberIdentityRepository extends JpaRepository<MemberIdentity, Long> {

    Optional<MemberIdentity> findByProviderAndProviderSubject(SocialProvider provider, String providerSubject);

    List<MemberIdentity> findByMemberId(Long memberId);

    Optional<MemberIdentity> findByMemberIdAndProvider(Long memberId, SocialProvider provider);
}
