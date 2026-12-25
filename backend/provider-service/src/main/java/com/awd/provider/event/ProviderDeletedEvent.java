package com.awd.provider.event;

import java.time.LocalDateTime;
import java.util.UUID;

/** Evenement publie apres suppression d'un profil prestataire. */
public record ProviderDeletedEvent(
        String eventId,
        ProviderEventType eventType,
        Long providerId,
        LocalDateTime timestamp,
        ProviderEventData data
) implements ProviderEvent {
    public static ProviderDeletedEvent of(Long providerId, ProviderEventData data) {
        return new ProviderDeletedEvent(
                UUID.randomUUID().toString(),
                ProviderEventType.PROVIDER_DELETED,
                providerId,
                LocalDateTime.now(),
                data
        );
    }
}
