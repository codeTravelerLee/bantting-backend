package com.bantting.member.model;

import com.bantting.global.model.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "member_payment_method")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberPaymentMethod extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethodType type;

    @Column(nullable = false)
    private String value;

    /** "본인 명의 계좌·링크입니다" 체크 시각. 남의 링크로 받는 사기를 줄이려는 장치 */
    @Column(name = "owner_confirmed_at", nullable = false)
    private Instant ownerConfirmedAt;

    public static MemberPaymentMethod register(Long memberId, PaymentMethodType type, String value, Instant now) {
        MemberPaymentMethod method = new MemberPaymentMethod();
        method.memberId = memberId;
        method.type = type;
        method.value = value;
        method.ownerConfirmedAt = now;
        return method;
    }

    public void change(String value, Instant now) {
        this.value = value;
        this.ownerConfirmedAt = now;
    }
}
