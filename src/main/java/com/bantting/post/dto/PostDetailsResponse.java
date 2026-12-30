package com.bantting.post.dto;

import com.bantting.post.model.DeliveryPost;
import com.bantting.post.model.GroupbuyKind;
import com.bantting.post.model.GroupbuyOption;
import com.bantting.post.model.GroupbuyPost;
import com.bantting.post.model.MealPost;
import com.bantting.post.model.Post;
import com.bantting.post.model.SubscriptionPost;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 카테고리별 필드를 한 객체에 평평하게 담음 (해당 없는 필드는 응답에서 빠짐).
 * OpenAPI의 oneOf보다 프론트 타입 생성·사용이 단순해서 고른 형태.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PostDetailsResponse(
        @Nullable String storeName,
        @Nullable Long minOrderAmount,
        @Nullable Long deliveryFee,
        @Nullable String serviceName,
        @Nullable String planName,
        @Nullable Long monthlyPrice,
        @Nullable Integer slots,
        @Nullable Long sharePerPerson,
        @Nullable GroupbuyKind kind,
        @Nullable String productName,
        @Nullable String productUrl,
        @Nullable Long unitPrice,
        @Nullable Integer targetQuantity,
        @Nullable List<String> options,
        @Nullable String menu,
        @Nullable Instant mealAt,
        @Nullable Integer maxPeople,
        @Nullable Boolean sameGenderOnly) {

    public static PostDetailsResponse from(Post post) {
        return switch (post) {
            case DeliveryPost d -> new PostDetailsResponse(d.getStoreName(), d.getMinOrderAmount(), d.getDeliveryFee(),
                    null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
            case SubscriptionPost s -> new PostDetailsResponse(null, null, null, s.getServiceName(), s.getPlanName(),
                    s.getMonthlyPrice(), s.getSlots(), s.sharePerPerson(), null, null, null, null, null, null, null, null, null, null);
            case GroupbuyPost g -> new PostDetailsResponse(null, null, null, null, null, null, null, null, g.getKind(),
                    g.getProductName(), g.getProductUrl(), g.getUnitPrice(), g.getTargetQuantity(),
                    g.getOptions().stream().map(GroupbuyOption::getLabel).toList(), null, null, null, null);
            case MealPost m -> new PostDetailsResponse(null, null, null, null, null, null, null, null, null, null, null,
                    null, null, null, m.getMenu(), m.getMealAt(), m.getMaxPeople(), m.isSameGenderOnly());
            default -> throw new IllegalStateException("Unknown post type " + post.getClass());
        };
    }
}
