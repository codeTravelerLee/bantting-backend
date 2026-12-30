package com.bantting.post.model;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 구독반띵: 공식 가족·팀 요금제만 (계정 공유 금지는 약관에서). 월 요금 ÷ 인원. */
@Getter
@Entity
@Table(name = "post_subscription")
@DiscriminatorValue("SUBSCRIPTION")
@PrimaryKeyJoinColumn(name = "post_id")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SubscriptionPost extends Post {

    @Column(name = "service_name", nullable = false, length = 50)
    private String serviceName;

    @Column(name = "plan_name", nullable = false, length = 50)
    private String planName;

    @Column(name = "monthly_price", nullable = false)
    private long monthlyPrice;

    @Column(nullable = false)
    private int slots;

    public static SubscriptionPost create(
            UUID publicId, Long schoolId, Long campusId, Long authorId, String title, String body, Place place,
            Instant deadlineAt, int paymentDueMinutes, String serviceName, String planName, long monthlyPrice, int slots) {
        SubscriptionPost post = new SubscriptionPost();
        post.init(publicId, schoolId, campusId, authorId, title, body, place, deadlineAt, paymentDueMinutes);
        post.edit(serviceName, planName, monthlyPrice, slots);
        return post;
    }

    public void edit(String serviceName, String planName, long monthlyPrice, int slots) {
        this.serviceName = serviceName;
        this.planName = planName;
        this.monthlyPrice = monthlyPrice;
        this.slots = slots;
    }

    /** 1인 몫 (올림 — 방장이 손해 보지 않게) */
    public long sharePerPerson() {
        return (monthlyPrice + slots - 1) / slots;
    }

    @Override
    public boolean collectsPayment() {
        return true;
    }

    @Override
    public Integer capacity() {
        return slots;
    }
}
