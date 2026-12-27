package com.awd.monolith.notification.dto;

import com.awd.monolith.notification.entity.Notification;
import com.awd.monolith.notification.entity.NotificationCategory;
import com.awd.monolith.notification.entity.NotificationStatus;
import com.awd.monolith.notification.entity.NotificationType;

import java.time.LocalDateTime;

/**
 * API representation of a {@link Notification}.
 */
public record NotificationResponse(
        Long id,
        Long userId,
        String title,
        String message,
        NotificationType type,
        NotificationStatus status,
        LocalDateTime createdAt,
        LocalDateTime sentAt,
        LocalDateTime readAt,
        NotificationCategory category,
        Long referenceId
) {

    public NotificationResponse(
            Long id,
            Long userId,
            String title,
            String message,
            NotificationType type,
            NotificationStatus status,
            LocalDateTime createdAt,
            LocalDateTime sentAt
    ) {
        this(id, userId, title, message, type, status, createdAt, sentAt, null, null, null);
    }
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getUserId(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getType(),
                notification.getStatus(),
                notification.getCreatedAt(),
                notification.getSentAt(),
                notification.getReadAt(),
                notification.getCategory(),
                notification.getReferenceId()
        );
    }
}
