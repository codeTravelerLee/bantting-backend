package com.bantting.chat.controller;

import com.bantting.chat.dto.ChatMessageResponse;
import com.bantting.chat.dto.ChatRoomStateResponse;
import com.bantting.chat.dto.ReadRequest;
import com.bantting.chat.dto.SendMessageRequest;
import com.bantting.chat.service.ChatService;
import com.bantting.global.security.MemberPrincipal;
import com.bantting.global.web.CursorPage;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 채팅 REST: 지난 메시지, 읽음 위치. 보내기는 STOMP가 기본이고 REST는 웹소켓이 안 될 때의 대체 경로. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/posts/{postId}/messages")
public class ChatController {

    private final ChatService chatService;

    @GetMapping
    public CursorPage<ChatMessageResponse> history(
            @AuthenticationPrincipal MemberPrincipal principal,
            @PathVariable UUID postId,
            @RequestParam(required = false) @Nullable String cursor,
            @RequestParam(defaultValue = "50") int size) {
        return chatService.history(principal.memberId(), postId, cursor, Math.min(Math.max(size, 1), 100));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ChatMessageResponse send(
            @AuthenticationPrincipal MemberPrincipal principal,
            @PathVariable UUID postId,
            @Valid @RequestBody SendMessageRequest request) {
        return chatService.send(principal.memberId(), postId, request.content(), request.clientMessageId());
    }

    @GetMapping("/state")
    public ChatRoomStateResponse state(@AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId) {
        return chatService.state(principal.memberId(), postId);
    }

    @PutMapping("/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(
            @AuthenticationPrincipal MemberPrincipal principal, @PathVariable UUID postId, @Valid @RequestBody ReadRequest request) {
        chatService.markRead(principal.memberId(), postId, request.lastReadMessageId());
    }
}
