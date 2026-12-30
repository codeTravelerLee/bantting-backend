package com.bantting.member.dto;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** 다른 사람의 프로필 (신뢰 지표). 평균 별점은 후기가 없으면 null. */
public record PublicProfileResponse(
        UUID id,
        String nickname,
        String campusShortName,
        int completedCount,
        int hostedCount,
        int reviewCount,
        @Nullable Double ratingAverage,
        boolean blockedByMe) {}
