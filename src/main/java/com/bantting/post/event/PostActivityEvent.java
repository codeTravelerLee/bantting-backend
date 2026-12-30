package com.bantting.post.event;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * 글에서 일어난 일. 알림·채팅 시스템 메시지가 커밋 후에 들음 (BE-26).
 * post는 듣는 쪽을 모름 → 알림 방식이 바뀌어도 post 코드는 그대로.
 *
 * @param actorId 행동한 사람 (자동 처리면 null)
 * @param recipientIds 알림을 받을 사람들
 */
public record PostActivityEvent(
        Type type,
        Long postId,
        UUID postPublicId,
        String title,
        Long hostId,
        @Nullable Long actorId,
        List<Long> recipientIds,
        @Nullable Instant dueAt) {

    public enum Type {
        JOINED,
        LEFT,
        CLOSED,
        PAYMENT_SENT,
        PAYMENT_CONFIRMED,
        PAYMENT_NOT_RECEIVED,
        PARTICIPANT_REMOVED,
        EDITED_NEEDS_RECONFIRM,
        RECONFIRM_EXPIRED,
        CANCELLED,
        COMPLETED,
        PAYMENT_OVERDUE
    }
}
