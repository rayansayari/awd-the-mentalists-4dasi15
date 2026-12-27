package com.awd.monolith.notification.event;

import com.awd.monolith.notification.entity.NotificationCategory;

/**
 * Notification to create for one recipient of an event.
 */
public record NotificationMessage(
        String eventId,
        Long userId,
        NotificationCategory category,
        Long referenceId,
        String title,
        String message
) {
}
