package com.awd.provider.event;

import java.time.LocalDateTime;
import java.util.UUID;

/** Evenement publie apres mise a jour du profil, statut, competences ou zones d'un prestataire. */
public record ProviderUpdatedEvent(
        String eventId,
        ProviderEventType eventType,
        Long providerId,
        LocalDateTime timestamp,
        ProviderEventData data
) implements ProviderEvent {
    public static ProviderUpdatedEvent of(Long providerId, ProviderEventData data) {
        return new ProviderUpdatedEvent(
                UUID.randomUUID().toString(),
                ProviderEventType.PROVIDER_UPDATED,
                providerId,
                LocalDateTime.now(),
                data
        );
    }
}
