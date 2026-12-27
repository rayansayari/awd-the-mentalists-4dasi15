package com.awd.monolith.notification.event;

/**
 * Event published by the User Service on {@code user.events.exchange} (flat format, without envelope).
 */
public record UserEvent(String eventId, String eventType, Long userId, String name) {
}
