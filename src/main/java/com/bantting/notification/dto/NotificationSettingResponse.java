package com.bantting.notification.dto;

import com.bantting.notification.model.NotificationType;

/** @param locked 끌 수 없는 알림 (보안·제재·신고 결과) */
public record NotificationSettingResponse(NotificationType type, boolean enabled, boolean locked) {}
