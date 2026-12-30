package com.bantting.review.dto;

import com.bantting.review.model.ReviewTag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record ReviewRequest(
        @NotNull UUID revieweeId,
        @Min(1) @Max(5) int rating,
        @Nullable @Size(max = 500) String comment,
        @Nullable @Size(max = 5) Set<ReviewTag> tags) {}
