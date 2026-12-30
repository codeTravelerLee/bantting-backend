package com.bantting.notification.dto;

import com.bantting.notification.model.NotificationType;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** 다른 기능이 "이 사람들에게 이 알림을" 보낼 때 쓰는 명령 */
public record Notice(NotificationType type, List<Long> recipientIds, String message, @Nullable String link) {}
