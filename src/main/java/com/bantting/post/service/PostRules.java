package com.bantting.post.service;

import com.bantting.global.error.BusinessException;
import com.bantting.global.error.ErrorCode;
import com.bantting.post.dto.JoinRequest;
import com.bantting.post.dto.PostDetailsRequest;
import com.bantting.post.model.DeliveryPost;
import com.bantting.post.model.GroupbuyOption;
import com.bantting.post.model.GroupbuyPost;
import com.bantting.post.model.MealPost;
import com.bantting.post.model.Participation;
import com.bantting.post.model.Post;
import com.bantting.post.model.PostCategory;
import com.bantting.post.model.SubscriptionPost;
import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** 카테고리별 입력 검사와 금액 계산. 상태가 없는 순수 함수라 단위 테스트하기 쉬움. */
final class PostRules {

    /** 완료 3회 미만 방장은 1인당 10만원까지 (TR-06) */
    static final long NEW_HOST_LIMIT = 100_000;
    static final int TRUSTED_HOST_COMPLETED = 3;

    private PostRules() {}

    static void validateDetails(PostCategory category, PostDetailsRequest d) {
        boolean ok = switch (category) {
            case DELIVERY -> notBlank(d.storeName()) && d.minOrderAmount() != null && d.deliveryFee() != null;
            case SUBSCRIPTION -> notBlank(d.serviceName()) && notBlank(d.planName()) && d.monthlyPrice() != null && d.slots() != null;
            case GROUPBUY -> d.kind() != null && notBlank(d.productName()) && d.unitPrice() != null && d.targetQuantity() != null;
            case MEAL -> notBlank(d.menu()) && d.mealAt() != null && d.maxPeople() != null;
        };
        if (!ok) {
            throw new BusinessException(ErrorCode.POST_DETAILS_INVALID);
        }
    }

    static void validateSchedule(Post post, Instant now) {
        if (!post.getDeadlineAt().isAfter(now) || post.getDeadlineAt().isAfter(now.plus(Post.MAX_RECRUIT))) {
            throw new BusinessException(ErrorCode.POST_DEADLINE_INVALID);
        }
        if (post instanceof MealPost meal && meal.getMealAt().isBefore(post.getDeadlineAt())) {
            throw new BusinessException(ErrorCode.POST_DEADLINE_INVALID, "모집 마감은 식사 시간 전이어야 해요.");
        }
        if (post.collectsPayment()) {
            Integer minutes = post.getPaymentDueMinutes();
            if (minutes == null
                    || Duration.ofMinutes(minutes).compareTo(post.minPaymentDue()) < 0
                    || Duration.ofMinutes(minutes).compareTo(post.maxPaymentDue()) > 0) {
                throw new BusinessException(ErrorCode.POST_PAYMENT_DUE_INVALID);
            }
        }
    }

    /** 참여 입력값을 카테고리에 맞게 정리. 쓰지 않는 값은 버림. */
    static Entry normalizeEntry(Post post, JoinRequest request) {
        return switch (post) {
            case DeliveryPost ignored -> {
                if (request.amount() == null) {
                    throw new BusinessException(ErrorCode.PARTICIPATION_INPUT_INVALID, "담을 금액을 입력해 주세요.");
                }
                yield new Entry(request.amount(), null, null);
            }
            case GroupbuyPost g -> {
                int quantity = request.quantity() == null ? 1 : request.quantity();
                Long optionId = null;
                if (!g.getOptions().isEmpty()) {
                    GroupbuyOption option = request.option() == null ? null : g.findOption(request.option());
                    if (option == null) {
                        throw new BusinessException(ErrorCode.PARTICIPATION_INPUT_INVALID, "옵션을 골라 주세요.");
                    }
                    optionId = option.getId();
                }
                yield new Entry(null, quantity, optionId);
            }
            default -> new Entry(null, null, null);
        };
    }

    /** 참여 시점의 예상 금액 (신규 방장 한도 검사용). 배달비 몫은 인원이 늘수록 줄어드니 지금 인원 기준으로 넉넉히. */
    static long estimateOwed(Post post, Entry entry) {
        return switch (post) {
            case DeliveryPost d -> nz(entry.amount()) + ceilDiv(d.getDeliveryFee(), Math.max(1, d.getParticipantCount() + 1));
            case SubscriptionPost s -> s.sharePerPerson();
            case GroupbuyPost g -> g.getUnitPrice() * (entry.quantity() == null ? 1 : entry.quantity());
            default -> 0;
        };
    }

    /** 마감 시점 확정 금액 (TR-03). 배달비는 참여 인원(방장 포함)으로 나눠 올림. */
    static long owedAtClose(Post post, Participation p, int activeCount) {
        return switch (post) {
            case DeliveryPost d -> p.amountOrZero() + ceilDiv(d.getDeliveryFee(), Math.max(1, activeCount));
            case SubscriptionPost s -> s.sharePerPerson();
            case GroupbuyPost g -> g.getUnitPrice() * p.quantityOrZero();
            default -> 0;
        };
    }

    static void requireWithinNewHostLimit(int hostCompletedCount, long owed) {
        if (hostCompletedCount < TRUSTED_HOST_COMPLETED && owed > NEW_HOST_LIMIT) {
            throw new BusinessException(ErrorCode.POST_NEW_HOST_LIMIT);
        }
    }

    static long ceilDiv(long a, long b) {
        return (a + b - 1) / b;
    }

    private static long nz(@Nullable Long v) {
        return v == null ? 0 : v;
    }

    private static boolean notBlank(@Nullable String s) {
        return s != null && !s.isBlank();
    }

    record Entry(@Nullable Long amount, @Nullable Integer quantity, @Nullable Long optionId) {}
}
