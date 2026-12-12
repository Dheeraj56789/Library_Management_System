package com.librasphere.dto;

import com.librasphere.entity.enums.NotificationType;
import java.time.LocalDateTime;

public final class NotificationDtos {
    private NotificationDtos() {}

    public record NotificationResponse(
            Long id,
            NotificationType type,
            String title,
            String message,
            boolean read,
            LocalDateTime readAt,
            String referenceType,
            Long referenceId,
            LocalDateTime createdAt
    ) {}

    public record UnreadCountResponse(long unreadCount) {}
}
