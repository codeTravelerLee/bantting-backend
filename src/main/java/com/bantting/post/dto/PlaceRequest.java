package com.bantting.post.dto;

import com.bantting.post.model.PlaceSource;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

/** 한국 영역 대략의 위경도 범위로 막음 (잘못된 축 순서 실수도 여기서 걸림). */
public record PlaceRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull @DecimalMin("33.0") @DecimalMax("39.0") BigDecimal lat,
        @NotNull @DecimalMin("124.0") @DecimalMax("132.0") BigDecimal lng,
        @NotNull PlaceSource source,
        @Nullable Long meetingPlaceId,
        @Nullable @Size(max = 30) String kakaoPlaceId) {}
