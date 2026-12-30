package com.bantting.notification.dto;

import com.bantting.notification.model.NotificationType;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record NotificationResponse(
        Long id, NotificationType type, String message, @Nullable String link, boolean read, Instant createdAt) {}
