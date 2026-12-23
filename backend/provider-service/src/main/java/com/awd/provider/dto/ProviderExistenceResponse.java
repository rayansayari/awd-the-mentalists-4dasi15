package com.awd.provider.dto;

import com.awd.provider.enums.ProviderStatus;

/** Reponse minimale de verification d'existence et de statut d'un prestataire. */
public record ProviderExistenceResponse(
        Long providerId,
        boolean exists,
        ProviderStatus status
) {}
