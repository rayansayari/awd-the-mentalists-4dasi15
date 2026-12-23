package com.awd.provider.event;

import java.time.LocalDateTime;

/** Contrat commun des evenements publies par le Provider Service. */
public sealed interface ProviderEvent permits ProviderCreatedEvent, ProviderUpdatedEvent, ProviderDeletedEvent {
    String eventId();
    ProviderEventType eventType();
    Long providerId();
    LocalDateTime timestamp();
    ProviderEventData data();
}
