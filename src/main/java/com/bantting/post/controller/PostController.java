package com.bantting.post.controller;

import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.web.CursorPage;
import com.bantting.post.dto.CreatePostRequest;
import com.bantting.post.dto.JoinRequest;
import com.bantting.post.dto.OwnerActionRequest;
import com.bantting.post.dto.PostDetailResponse;
import com.bantting.post.dto.PostSummaryResponse;
import com.bantting.post.dto.UpdatePostRequest;
import com.bantting.post.model.PostCategory;
import com.bantting.post.service.ParticipationService;
import com.bantting.post.service.PostCommandService;
import com.bantting.post.service.PostQueryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/posts")
public class PostController {

    private final PostCommandService postCommandService;
    private final PostQueryService postQueryService;
    private final ParticipationService participationService;

    @GetMapping
    public CursorPage<PostSummaryResponse> feed(
            @AuthenticationPrincipal MemberPrincipal principal,
            @RequestParam(required = false) @Nullable String campus,
            @RequestParam(required = false) @Nullable PostCategory category,
            @RequestParam(defaultValue = "DEADLINE") PostQueryService.Sort sort,
            @RequestParam(required = false) @Nullable String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return postQueryService.feed(principal.memberId(), campus, category, sort, cursor, size);
    }

    @GetMapping("/search")
    public CursorPage<PostSummaryResponse> search(
            @AuthenticationPrincipal MemberPrincipal principal,
            @RequestParam @Size(max = 50) String q,
            @RequestParam(required = false) @Nullable String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return postQueryService.search(principal.memberId(), q, cursor, size);
    }

    /** 지도 화면 범위 안의 글 (MP-03) */
    @GetMapping("/map")
    public List<PostSummaryResponse> map(
            @AuthenticationPrincipal MemberPrincipal principal,
            @RequestParam(required = false) @Nullable String campus,
            @RequestParam BigDecimal south,
            @RequestParam BigDecimal north,
            @RequestParam BigDecimal west,
            @RequestParam BigDecimal east) {
        return postQueryService.inBounds(principal.memberId(), campus, south, north, west, east);
    }

    @GetMapping("/mine")
    public CursorPage<PostSummaryResponse> mine(
            @AuthenticationPrincipal MemberPrincipal principal,
            @RequestParam(defaultValue = "JOINED") PostQueryService.Mine role,
            @RequestParam(required = false) @Nullable String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        return postQueryService.mine(principal.memberId(), role, cursor, size);
    }

    @PostMapping
    public ResponseEntity<Map<String, UUID>> create(
            @AuthenticationPrincipal MemberPrincipal principal, @Valid @RequestBody CreatePostRequest request) {
        UUID id = postCommandService.create(principal.memberId(), request);
        return ResponseEntity.created(URI.create("/api/v1/posts/" + id)).body(Map.of("id", id));
    }

    @GetMapping("/{postId}")
    public PostDetailResponse detail(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId) {
        return postQueryService.detail(principal.memberId(), postId);
    }

    @PutMapping("/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(
            @AuthenticationPrincipal MemberPrincipal principal,
            @PathVariable UUID postId,
            @Valid @RequestBody UpdatePostRequest request) {
        postCommandService.update(principal.memberId(), postId, request);
    }

    @PostMapping("/{postId}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId) {
        postCommandService.cancel(principal.memberId(), postId);
    }

    // ---- 참여 ----

    @PostMapping("/{postId}/participation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void join(
            @AuthenticationPrincipal MemberPrincipal principal,
            @PathVariable UUID postId,
            @Valid @RequestBody JoinRequest request) {
        participationService.join(principal.memberId(), postId, request);
    }

    @PatchMapping("/{postId}/participation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeEntry(
            @AuthenticationPrincipal MemberPrincipal principal,
            @PathVariable UUID postId,
            @Valid @RequestBody JoinRequest request) {
        participationService.changeEntry(principal.memberId(), postId, request);
    }

    @DeleteMapping("/{postId}/participation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leave(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId) {
        participationService.leave(principal.memberId(), postId);
    }

    @PostMapping("/{postId}/participation/reconfirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reconfirm(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId) {
        participationService.reconfirm(principal.memberId(), postId);
    }

    /** 참여자: "송금했어요" 표시 / 취소 */
    @PutMapping("/{postId}/participation/sent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markSent(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId) {
        participationService.markSent(principal.memberId(), postId, true);
    }

    @DeleteMapping("/{postId}/participation/sent")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unmarkSent(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId) {
        participationService.markSent(principal.memberId(), postId, false);
    }

    // ---- 방장 ----

    @PostMapping("/{postId}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId) {
        participationService.close(principal.memberId(), postId);
    }

    @PutMapping("/{postId}/participants/{memberId}/confirmed")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(
            @AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId, @PathVariable UUID memberId) {
        participationService.confirmPayment(principal.memberId(), postId, memberId, true);
    }

    @DeleteMapping("/{postId}/participants/{memberId}/confirmed")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unconfirm(
            @AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId, @PathVariable UUID memberId) {
        participationService.confirmPayment(principal.memberId(), postId, memberId, false);
    }

    /** 방장: 보냈다고 했는데 통장에 없어요 → 송금 전으로 */
    @PostMapping("/{postId}/participants/{memberId}/not-received")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void notReceived(
            @AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId, @PathVariable UUID memberId) {
        participationService.rejectSent(principal.memberId(), postId, memberId);
    }

    @PostMapping("/{postId}/participants/{memberId}/remove")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(
            @AuthenticationPrincipal MemberPrincipal principal,
            @PathVariable UUID postId,
            @PathVariable UUID memberId,
            @Valid @RequestBody OwnerActionRequest request) {
        participationService.remove(principal.memberId(), postId, memberId, request.reason());
    }

    @PostMapping("/{postId}/complete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId) {
        participationService.complete(principal.memberId(), postId);
    }
}
