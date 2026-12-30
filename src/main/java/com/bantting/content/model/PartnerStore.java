package com.bantting.content.model;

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

/** 제휴 가게 (배달반띵 혜택 표시) */
@Getter
@Entity
@Table(name = "partner_store")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PartnerStore extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "school_id", nullable = false)
    private Long schoolId;

    @Column(name = "campus_id")
    private @Nullable Long campusId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "kakao_place_id", length = 30)
    private @Nullable String kakaoPlaceId;

    @Column(name = "benefit_text", nullable = false, length = 200)
    private String benefitText;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at")
    private @Nullable Instant endsAt;

    @Column(name = "is_active", nullable = false)
    private boolean active;
}
