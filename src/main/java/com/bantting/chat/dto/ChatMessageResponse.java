package com.bantting.chat.dto;

import com.bantting.chat.model.ChatMessageType;
import com.bantting.member.dto.MemberSummary;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** @param sender 시스템 메시지면 null */
public record ChatMessageResponse(
        Long id, ChatMessageType type, @Nullable MemberSummary sender, String content, @Nullable String clientMessageId,
        Instant createdAt) {}
