package com.bantting.content.dto;

import org.jspecify.annotations.Nullable;

/** @param imageUrl 오브젝트 스토리지 공개 주소 (CDN 앞단 주소 + 키) */
public record BannerResponse(Long id, String title, String imageUrl, @Nullable String linkUrl) {}
