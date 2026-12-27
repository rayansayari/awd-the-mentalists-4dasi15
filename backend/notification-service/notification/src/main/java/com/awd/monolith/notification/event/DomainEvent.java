package com.awd.monolith.notification.event;

import java.util.Map;

/**
 * Standard RE'SERV envelope {eventId, eventType, data} published on the {@code awd.events} exchange.
 */
public record DomainEvent(String eventId, String eventType, Map<String, Object> data) {
}
