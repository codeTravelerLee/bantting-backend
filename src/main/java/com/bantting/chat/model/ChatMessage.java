package com.bantting.chat.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/** 글마다 하나의 채팅방. 1년 보관 후 배치가 지움 (DB-08). */
@Getter
@Entity
@Table(name = "chat_message")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "post_id", nullable = false)
    private Long postId;

    @Column(name = "sender_id")
    private @Nullable Long senderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ChatMessageType type;

    @Column(nullable = false, length = 1000)
    private String content;

    /** 재전송 중복 방지 키 (클라이언트가 만든 UUID). 네트워크가 끊겨 다시 보내도 한 번만 저장됨. */
    @Column(name = "client_message_id", length = 36)
    private @Nullable String clientMessageId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "deleted_at")
    private @Nullable Instant deletedAt;

    public static ChatMessage text(Long postId, Long senderId, String content, @Nullable String clientMessageId, Instant now) {
        ChatMessage m = new ChatMessage();
        m.postId = postId;
        m.senderId = senderId;
        m.type = ChatMessageType.TEXT;
        m.content = content;
        m.clientMessageId = clientMessageId;
        m.createdAt = now;
        return m;
    }

    public void hide(Instant now) {
        this.deletedAt = now;
    }

    public static ChatMessage system(Long postId, String content, Instant now) {
        ChatMessage m = new ChatMessage();
        m.postId = postId;
        m.type = ChatMessageType.SYSTEM;
        m.content = content;
        m.createdAt = now;
        return m;
    }
}
