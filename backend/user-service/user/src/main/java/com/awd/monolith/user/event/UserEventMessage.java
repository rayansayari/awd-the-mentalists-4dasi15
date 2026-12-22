package com.awd.monolith.user.event;

import com.awd.monolith.user.entity.Role;
import com.awd.monolith.user.entity.User;
import java.time.Instant;
import java.util.UUID;

/**
 * Canonical schema for user lifecycle events published to RabbitMQ.
 */
public record UserEventMessage(
        String eventId,
        UserEventType eventType,
        Instant occurredAt,
        Long userId,
        String name,
        String lastname,
        String email,
        Role role,
        String imageUrl
) {
    public static UserEventMessage of(UserEventType eventType, User user) {
        return new UserEventMessage(
                UUID.randomUUID().toString(),
                eventType,
                Instant.now(),
                user.getId(),
                user.getName(),
                user.getLastname(),
                user.getEmail(),
                user.getRole(),
                user.getImageUrl()
        );
    }
}
