package com.bantting.post.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/**
 * 만남·수령 장소 (MP-04). 카카오 검색 결과 자체는 저장하지 않음 — 사용자가 확정한 이름·핀 좌표와 장소 ID만.
 */
@Embeddable
public record Place(
        @Column(name = "place_name", nullable = false, length = 100) String name,
        @Column(name = "place_lat", nullable = false, precision = 9, scale = 6) BigDecimal lat,
        @Column(name = "place_lng", nullable = false, precision = 9, scale = 6) BigDecimal lng,
        @Enumerated(EnumType.STRING) @Column(name = "place_source", nullable = false, length = 20) PlaceSource source,
        @Column(name = "meeting_place_id") @Nullable Long meetingPlaceId,
        @Column(name = "kakao_place_id", length = 30) @Nullable String kakaoPlaceId) {}
