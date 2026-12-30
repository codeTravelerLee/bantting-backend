package com.bantting.post.model;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/** 배달반띵: 최소주문금액을 같이 채움. 각자 담은 금액 + 배달비 1/n. */
@Getter
@Entity
@Table(name = "post_delivery")
@DiscriminatorValue("DELIVERY")
@PrimaryKeyJoinColumn(name = "post_id")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DeliveryPost extends Post {

    @Column(name = "store_name", nullable = false, length = 100)
    private String storeName;

    @Column(name = "store_kakao_place_id", length = 30)
    private @Nullable String storeKakaoPlaceId;

    @Column(name = "min_order_amount", nullable = false)
    private long minOrderAmount;

    @Column(name = "delivery_fee", nullable = false)
    private long deliveryFee;

    public static DeliveryPost create(
            UUID publicId, Long schoolId, Long campusId, Long authorId, String title, String body, Place place,
            Instant deadlineAt, int paymentDueMinutes, String storeName, @Nullable String storeKakaoPlaceId,
            long minOrderAmount, long deliveryFee) {
        DeliveryPost post = new DeliveryPost();
        post.init(publicId, schoolId, campusId, authorId, title, body, place, deadlineAt, paymentDueMinutes);
        post.edit(storeName, storeKakaoPlaceId, minOrderAmount, deliveryFee);
        return post;
    }

    public void edit(String storeName, @Nullable String storeKakaoPlaceId, long minOrderAmount, long deliveryFee) {
        this.storeName = storeName;
        this.storeKakaoPlaceId = storeKakaoPlaceId;
        this.minOrderAmount = minOrderAmount;
        this.deliveryFee = deliveryFee;
    }

    @Override
    public boolean collectsPayment() {
        return true;
    }

    @Override
    public @Nullable Integer capacity() {
        return null;
    }

    @Override
    public Duration minPaymentDue() {
        return Duration.ofMinutes(10);
    }

    @Override
    public Duration maxPaymentDue() {
        return Duration.ofHours(3);
    }
}
