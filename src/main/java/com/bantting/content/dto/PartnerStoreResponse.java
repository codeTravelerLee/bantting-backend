package com.bantting.content.dto;

import org.jspecify.annotations.Nullable;

public record PartnerStoreResponse(Long id, String name, @Nullable String kakaoPlaceId, String benefitText) {}
