package com.bantting.review.dto;

import com.bantting.member.dto.MemberSummary;
import com.bantting.review.model.ReviewTag;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

public record ReviewResponse(
        Long id, MemberSummary reviewer, int rating, @Nullable String comment, List<ReviewTag> tags, @Nullable String reply,
        Instant createdAt) {}
