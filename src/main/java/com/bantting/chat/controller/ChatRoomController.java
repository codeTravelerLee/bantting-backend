package com.bantting.chat.controller;

import com.bantting.chat.dto.ChatRoomResponse;
import com.bantting.chat.service.ChatService;
import com.bantting.global.security.MemberPrincipal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 채팅 탭: 내가 참여 중인 반띵의 채팅방 목록 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/chats")
public class ChatRoomController {

    private final ChatService chatService;

    @GetMapping
    public List<ChatRoomResponse> rooms(@AuthenticationPrincipal MemberPrincipal principal) {
        return chatService.rooms(principal.memberId());
    }
}
