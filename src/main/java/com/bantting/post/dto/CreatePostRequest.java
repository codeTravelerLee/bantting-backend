package com.bantting.post.dto;

import com.bantting.post.model.PostCategory;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * @param paymentDueMinutes 마감 후 송금 기한 (방장이 정함, TR-04). 한끼는 비움
 * @param imageKeys 업로드 주소로 올린 사진 키, 보여줄 순서대로 (없으면 사진 없음)
 * @param hostEntry 방장 본인의 몫 (배달: 담은 금액, 공구: 수량)
 */
public record CreatePostRequest(
        @NotNull PostCategory category,
        @NotBlank @Size(max = 40) String title,
        @NotNull @Size(max = 2000) String body,
        @NotNull @Valid PlaceRequest place,
        @NotNull Instant deadlineAt,
        @Nullable Integer paymentDueMinutes,
        @NotNull @Valid PostDetailsRequest details,
        @NotNull @Valid JoinRequest hostEntry,
        @Nullable @Size(max = 5) List<@NotBlank @Size(max = 300) String> imageKeys) {}
