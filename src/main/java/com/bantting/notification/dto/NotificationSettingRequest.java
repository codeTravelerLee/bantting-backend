package com.bantting.notification.dto;

import com.bantting.notification.model.NotificationType;
import jakarta.validation.constraints.NotNull;

public record NotificationSettingRequest(@NotNull NotificationType type, boolean enabled) {}
