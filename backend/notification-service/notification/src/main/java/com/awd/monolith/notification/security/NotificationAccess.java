package com.awd.monolith.notification.security;

import com.awd.monolith.notification.repository.NotificationRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Ownership check used by the controller security expressions.
 */
@Component
public class NotificationAccess {

    private final NotificationRepository notificationRepository;

    public NotificationAccess(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /**
     * A missing notification is let through, so that the service answers 404.
     */
    public boolean isOwner(Long notificationId, Authentication authentication) {
        return notificationRepository.findById(notificationId)
                .map(notification -> notification.getUserId().toString().equals(authentication.getName()))
                .orElse(true);
    }
}
