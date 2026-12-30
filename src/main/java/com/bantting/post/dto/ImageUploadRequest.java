package com.bantting.post.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 사진 올리기 전에 업로드 주소를 받음. 앱이 미리 줄이고(긴 변 1600px) 위치 정보(EXIF)를 지운 뒤 보냄.
 *
 * @param size 바이트. 서버가 올라온 파일을 다시 확인함
 */
public record ImageUploadRequest(
        @NotNull @Pattern(regexp = "image/(jpeg|png|webp)") String contentType,
        @Min(1) @Max(10 * 1024 * 1024) long size,
        @Min(1) @Max(4096) int width,
        @Min(1) @Max(4096) int height) {}
