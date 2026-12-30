package com.bantting.member.model;

import com.bantting.global.model.BaseTimeEntity;
import com.bantting.global.security.SocialProvider;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원에 연결된 소셜 계정. 제공자의 sub(사용자 고유 ID)만 저장하고 토큰은 저장하지 않음 —
 * 우리는 로그인 순간에만 제공자를 쓰고, 그 뒤로 제공자 API를 부를 일이 없음.
 */
@Getter
@Entity
@Table(name = "member_identity")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberIdentity extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SocialProvider provider;

    @Column(name = "provider_subject", nullable = false)
    private String providerSubject;

    public static MemberIdentity link(Long memberId, SocialProvider provider, String subject) {
        MemberIdentity identity = new MemberIdentity();
        identity.memberId = memberId;
        identity.provider = provider;
        identity.providerSubject = subject;
        return identity;
    }
}
