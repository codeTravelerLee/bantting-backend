package com.bantting.post.model;

import com.bantting.member.model.Gender;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/** 한끼반띵: 밥친구. 돈은 각자 계산하므로 입금 단계가 없음. 같은 성별만 옵션 (FE-11). */
@Getter
@Entity
@Table(name = "post_meal")
@DiscriminatorValue("MEAL")
@PrimaryKeyJoinColumn(name = "post_id")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MealPost extends Post {

    @Column(nullable = false, length = 100)
    private String menu;

    @Column(name = "restaurant_kakao_place_id", length = 30)
    private @Nullable String restaurantKakaoPlaceId;

    @Column(name = "meal_at", nullable = false)
    private Instant mealAt;

    @Column(name = "max_people", nullable = false)
    private int maxPeople;

    @Column(name = "same_gender_only", nullable = false)
    private boolean sameGenderOnly;

    /** 같은 성별 제한의 기준. 글 쓸 때 방장 성별을 복사해 둠 (방장이 나중에 성별을 지워도 규칙 유지) */
    @Enumerated(EnumType.STRING)
    @Column(name = "host_gender", length = 10)
    private @Nullable Gender hostGender;

    public static MealPost create(
            UUID publicId, Long schoolId, Long campusId, Long authorId, String title, String body, Place place,
            Instant deadlineAt, String menu, @Nullable String restaurantKakaoPlaceId, Instant mealAt, int maxPeople,
            boolean sameGenderOnly, @Nullable Gender hostGender) {
        MealPost post = new MealPost();
        post.init(publicId, schoolId, campusId, authorId, title, body, place, deadlineAt, null);
        post.edit(menu, restaurantKakaoPlaceId, mealAt, maxPeople);
        post.sameGenderOnly = sameGenderOnly;
        post.hostGender = sameGenderOnly ? hostGender : null;
        return post;
    }

    public void edit(String menu, @Nullable String restaurantKakaoPlaceId, Instant mealAt, int maxPeople) {
        this.menu = menu;
        this.restaurantKakaoPlaceId = restaurantKakaoPlaceId;
        this.mealAt = mealAt;
        this.maxPeople = maxPeople;
    }

    @Override
    public boolean collectsPayment() {
        return false;
    }

    @Override
    public Integer capacity() {
        return maxPeople;
    }
}
