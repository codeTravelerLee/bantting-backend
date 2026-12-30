package com.bantting.notification.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 종류별 끄기. 행이 없으면 켜진 것. 보안·제재 알림은 끌 수 없음 (서비스에서 무시). */
@Getter
@Entity
@Table(name = "notification_setting")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationSetting {

    @EmbeddedId
    private Key id;

    @Column(name = "is_enabled", nullable = false)
    private boolean enabled;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static NotificationSetting of(Long memberId, NotificationType type, boolean enabled, Instant now) {
        NotificationSetting s = new NotificationSetting();
        s.id = new Key(memberId, type);
        s.enabled = enabled;
        s.updatedAt = now;
        return s;
    }

    public void change(boolean enabled, Instant now) {
        this.enabled = enabled;
        this.updatedAt = now;
    }

    @Embeddable
    public record Key(@Column(name = "member_id") Long memberId, @Enumerated(EnumType.STRING) @Column(name = "type", length = 40) NotificationType type)
            implements Serializable {}
}
