package com.bantting.post.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 모집 중에만 수정 가능. 카테고리·공구 종류·옵션은 바꿀 수 없음.
 *
 * @param imageKeys 수정 후 사진 전체, 순서대로. null이면 사진은 그대로 둠. 빠진 키는 지움
 */
public record UpdatePostRequest(
        @NotBlank @Size(max = 40) String title,
        @NotNull @Size(max = 2000) String body,
        @NotNull @Valid PlaceRequest place,
        @NotNull Instant deadlineAt,
        @Nullable Integer paymentDueMinutes,
        @NotNull @Valid PostDetailsRequest details,
        @Nullable @Size(max = 5) List<@NotBlank @Size(max = 300) String> imageKeys) {}
