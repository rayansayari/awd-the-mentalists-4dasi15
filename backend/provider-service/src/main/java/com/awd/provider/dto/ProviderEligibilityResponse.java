package com.awd.provider.dto;

import com.awd.provider.enums.ProviderStatus;

/** Reponse d'eligibilite d'un prestataire pour une competence et/ou une zone donnees. */
public record ProviderEligibilityResponse(
        Long providerId,
        boolean eligible,
        ProviderStatus status,
        boolean skillMatched,
        boolean zoneMatched
) {}
