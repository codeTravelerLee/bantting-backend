package com.bantting.chat.dto;

import com.bantting.post.dto.PostSummaryResponse;
import org.jspecify.annotations.Nullable;

/**
 * 채팅 탭의 방 한 개.
 *
 * @param lastMessage 아직 대화가 없으면 null
 * @param unreadCount 내 읽음 위치 뒤의, 남이 보낸 메시지·시스템 메시지 수
 */
public record ChatRoomResponse(PostSummaryResponse post, @Nullable ChatMessageResponse lastMessage, long unreadCount) {}
