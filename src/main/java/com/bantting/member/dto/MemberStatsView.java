package com.bantting.member.dto;

import org.jspecify.annotations.Nullable;

public record MemberStatsView(int completedCount, int hostedCount, int reviewCount, @Nullable Double ratingAverage) {}
