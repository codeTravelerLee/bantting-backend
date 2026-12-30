package com.bantting.post.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bantting.global.error.BusinessException;
import com.bantting.post.model.DeliveryPost;
import com.bantting.post.model.Participation;
import com.bantting.post.model.ParticipationRole;
import com.bantting.post.model.Place;
import com.bantting.post.model.PlaceSource;
import com.bantting.post.model.SubscriptionPost;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PostRulesTest {

    final Instant now = Instant.parse("2026-12-04T03:00:00Z");
    final Place place = new Place("정문", new BigDecimal("37.587400"), new BigDecimal("126.993000"), PlaceSource.CUSTOM_PIN, null, null);

    @Test
    void 배달비는_인원으로_나눠_올림한다() {
        DeliveryPost post = delivery(3000, 30);
        Participation p = Participation.join(1L, 2L, ParticipationRole.MEMBER, 12_000L, null, null, now);
        assertThat(PostRules.owedAtClose(post, p, 3)).isEqualTo(12_000 + 1000);
        assertThat(PostRules.owedAtClose(post, p, 7)).isEqualTo(12_000 + 429); // 3000/7 = 428.57 → 429
    }

    @Test
    void 구독은_월요금을_자리수로_나눠_올림한다() {
        SubscriptionPost post = SubscriptionPost.create(UUID.randomUUID(), 1L, 1L, 1L, "t", "", place,
                now.plus(Duration.ofHours(2)), 60, "유튜브", "패밀리", 23_900, 6);
        assertThat(post.sharePerPerson()).isEqualTo(3984); // 23900/6 = 3983.3
    }

    @Test
    void 배달_입금기한은_10분에서_3시간() {
        assertThatThrownBy(() -> PostRules.validateSchedule(delivery(1000, 5), now)).isInstanceOf(BusinessException.class);
        assertThatCode(() -> PostRules.validateSchedule(delivery(1000, 10), now)).doesNotThrowAnyException();
        assertThatThrownBy(() -> PostRules.validateSchedule(delivery(1000, 181), now)).isInstanceOf(BusinessException.class);
    }

    @Test
    void 완료_3회_미만_방장은_1인당_10만원까지() {
        assertThatThrownBy(() -> PostRules.requireWithinNewHostLimit(2, 100_001)).isInstanceOf(BusinessException.class);
        assertThatCode(() -> PostRules.requireWithinNewHostLimit(2, 100_000)).doesNotThrowAnyException();
        assertThatCode(() -> PostRules.requireWithinNewHostLimit(3, 500_000)).doesNotThrowAnyException();
    }

    @Test
    void 모집_마감은_14일_안이어야_한다() {
        DeliveryPost far = DeliveryPost.create(UUID.randomUUID(), 1L, 1L, 1L, "t", "", place, now.plus(Duration.ofDays(15)),
                30, "가게", null, 15_000, 3000);
        assertThatThrownBy(() -> PostRules.validateSchedule(far, now)).isInstanceOf(BusinessException.class);
    }

    private DeliveryPost delivery(long fee, int dueMinutes) {
        return DeliveryPost.create(UUID.randomUUID(), 1L, 1L, 1L, "치킨", "", place, now.plus(Duration.ofMinutes(30)),
                dueMinutes, "가게", null, 15_000, fee);
    }
}
