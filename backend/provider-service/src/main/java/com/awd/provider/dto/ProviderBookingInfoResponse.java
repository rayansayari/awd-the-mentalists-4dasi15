package com.awd.provider.dto;

import com.awd.provider.enums.ProviderStatus;

import java.util.List;

/**
 * Vue consolidee et non sensible destinee au Booking Service :
 * identifiant, statut, competences, zones d'intervention et disponibilites.
 */
public record ProviderBookingInfoResponse(
        Long id,
        Long userId,
        ProviderStatus status,
        boolean active,
        List<ProviderSkillResponse> skills,
        List<InterventionZoneResponse> zones,
        List<AvailabilityResponse> availabilities
) {}
