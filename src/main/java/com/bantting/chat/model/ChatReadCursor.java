package com.bantting.chat.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 내가 어디까지 읽었는지. 안 읽은 수 = 이 ID보다 큰 메시지 수. */
@Getter
@Entity
@Table(name = "chat_read_cursor")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatReadCursor {

    @EmbeddedId
    private Key id;

    @Column(name = "last_read_message_id", nullable = false)
    private Long lastReadMessageId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static ChatReadCursor of(Long postId, Long memberId, Long messageId, Instant now) {
        ChatReadCursor c = new ChatReadCursor();
        c.id = new Key(postId, memberId);
        c.lastReadMessageId = messageId;
        c.updatedAt = now;
        return c;
    }

    /** 뒤로 가지 않음 (늦게 도착한 요청이 읽음 위치를 되돌리지 않게) */
    public void advance(Long messageId, Instant now) {
        if (messageId > lastReadMessageId) {
            this.lastReadMessageId = messageId;
            this.updatedAt = now;
        }
    }

    @Embeddable
    public record Key(@Column(name = "post_id") Long postId, @Column(name = "member_id") Long memberId) implements Serializable {}
}
