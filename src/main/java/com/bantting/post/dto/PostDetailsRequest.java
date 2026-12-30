package com.bantting.post.dto;

import com.bantting.post.model.GroupbuyKind;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** 카테고리별 입력. 해당 카테고리 필드만 채움 — 필수 여부는 서비스가 카테고리를 보고 검사함. */
public record PostDetailsRequest(
        @Nullable @Size(max = 100) String storeName,
        @Nullable @Size(max = 30) String storeKakaoPlaceId,
        @Nullable @Min(1) Long minOrderAmount,
        @Nullable @Min(0) Long deliveryFee,
        @Nullable @Size(max = 50) String serviceName,
        @Nullable @Size(max = 50) String planName,
        @Nullable @Min(1) Long monthlyPrice,
        @Nullable @Min(2) @Max(10) Integer slots,
        @Nullable GroupbuyKind kind,
        @Nullable @Size(max = 100) String productName,
        @Nullable @Size(max = 500) String productUrl,
        @Nullable @Min(1) Long unitPrice,
        @Nullable @Min(1) Integer targetQuantity,
        @Nullable @Size(max = 20) List<@Size(min = 1, max = 30) String> options,
        @Nullable @Size(max = 100) String menu,
        @Nullable @Size(max = 30) String restaurantKakaoPlaceId,
        @Nullable Instant mealAt,
        @Nullable @Min(2) @Max(10) Integer maxPeople,
        @Nullable Boolean sameGenderOnly) {}
