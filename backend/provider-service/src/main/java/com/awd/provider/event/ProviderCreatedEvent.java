package com.awd.provider.event;

import java.time.LocalDateTime;
import java.util.UUID;

/** Evenement publie apres creation/initialisation d'un profil prestataire. */
public record ProviderCreatedEvent(
        String eventId,
        ProviderEventType eventType,
        Long providerId,
        LocalDateTime timestamp,
        ProviderEventData data
) implements ProviderEvent {
    public static ProviderCreatedEvent of(Long providerId, ProviderEventData data) {
        return new ProviderCreatedEvent(
                UUID.randomUUID().toString(),
                ProviderEventType.PROVIDER_CREATED,
                providerId,
                LocalDateTime.now(),
                data
        );
    }
}
