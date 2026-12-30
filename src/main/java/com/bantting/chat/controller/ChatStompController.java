package com.bantting.chat.controller;

import com.bantting.chat.dto.SendMessageRequest;
import com.bantting.chat.service.ChatService;
import com.bantting.global.error.BusinessException;
import com.bantting.global.security.MemberPrincipal;
import java.security.Principal;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

/** STOMP SEND /app/posts/{postId}/messages → 저장 → /topic/posts/{postId} 로 퍼짐 */
@Controller
@RequiredArgsConstructor
public class ChatStompController {

    private final ChatService chatService;

    @MessageMapping("/posts/{postId}/messages")
    public void send(@DestinationVariable UUID postId, @Payload SendMessageRequest request, Principal user) {
        if (request.content() == null || request.content().isBlank() || request.content().length() > 1000) {
            return;
        }
        chatService.send(memberId(user), postId, request.content(), request.clientMessageId());
    }

    /** 오류는 보낸 사람에게만 (/user/queue/errors) */
    @MessageExceptionHandler(BusinessException.class)
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public Map<String, String> onError(BusinessException e) {
        return Map.of("code", e.errorCode().name(), "detail", e.getMessage());
    }

    static Long memberId(Principal user) {
        return ((MemberPrincipal) ((Authentication) user).getPrincipal()).memberId();
    }
}
