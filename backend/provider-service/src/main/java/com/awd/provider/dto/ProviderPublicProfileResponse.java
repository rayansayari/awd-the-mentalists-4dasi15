package com.awd.provider.dto;

import com.awd.provider.enums.ProviderStatus;

import java.util.List;

/**
 * Profil public professionnel destine notamment au Review Service.
 * N'expose aucune donnee utilisateur sensible (ex: pas d'email).
 */
public record ProviderPublicProfileResponse(
        Long id,
        Long userId,
        String professionalName,
        String description,
        Integer experienceYears,
        ProviderStatus status,
        List<String> skills,
        List<String> serviceZones
) {}
