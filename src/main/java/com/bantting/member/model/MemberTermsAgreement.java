package com.bantting.member.model;

import com.bantting.global.model.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/** 누가 어떤 버전에 언제 동의했는지. 분쟁 때 증거라 지우지 않음. */
@Getter
@Entity
@Table(name = "member_terms_agreement")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberTermsAgreement extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Column(name = "terms_id", nullable = false)
    private Long termsId;

    @Column(name = "agreed_at", nullable = false)
    private Instant agreedAt;

    @Column(name = "withdrawn_at")
    private @Nullable Instant withdrawnAt;

    public static MemberTermsAgreement agree(Long memberId, Long termsId, Instant now) {
        MemberTermsAgreement agreement = new MemberTermsAgreement();
        agreement.memberId = memberId;
        agreement.termsId = termsId;
        agreement.agreedAt = now;
        return agreement;
    }
}
