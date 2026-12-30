package com.bantting.review.controller;

import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.web.CursorPage;
import com.bantting.review.dto.ReplyRequest;
import com.bantting.review.dto.ReviewRequest;
import com.bantting.review.dto.ReviewResponse;
import com.bantting.review.dto.ReviewTargetResponse;
import com.bantting.review.service.ReviewService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @PostMapping("/api/v1/posts/{postId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public void write(
            @AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId, @Valid @RequestBody ReviewRequest request) {
        reviewService.write(principal.memberId(), postId, request);
    }

    @GetMapping("/api/v1/posts/{postId}/review-targets")
    public List<ReviewTargetResponse> targets(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId) {
        return reviewService.targets(principal.memberId(), postId);
    }

    @GetMapping("/api/v1/members/{memberId}/reviews")
    public CursorPage<ReviewResponse> received(@PathVariable UUID memberId, @RequestParam(required = false) @Nullable String cursor) {
        return reviewService.received(memberId, cursor, 20);
    }

    @PostMapping("/api/v1/reviews/{reviewId}/reply")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reply(
            @AuthenticationPrincipal MemberPrincipal principal, @PathVariable Long reviewId, @Valid @RequestBody ReplyRequest request) {
        reviewService.reply(principal.memberId(), reviewId, request.reply());
    }
}
