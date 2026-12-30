package com.bantting.notification.model;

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

/** 인앱 알림함 한 줄. 문구는 만들 때 정해서 payload에 넣음 (나중에 글 제목이 바뀌어도 그때의 알림 그대로). */
@Getter
@Entity
@Table(name = "notification")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private NotificationType type;

    /** {"message":"...","link":"/posts/..."} */
    @Column(nullable = false, columnDefinition = "json")
    private String payload;

    @Column(name = "read_at")
    private @Nullable Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static Notification of(Long memberId, NotificationType type, String payloadJson, Instant now) {
        Notification n = new Notification();
        n.memberId = memberId;
        n.type = type;
        n.payload = payloadJson;
        n.createdAt = now;
        return n;
    }

    public void markRead(Instant now) {
        if (readAt == null) {
            readAt = now;
        }
    }
}
