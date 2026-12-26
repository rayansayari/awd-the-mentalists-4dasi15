package com.reserv.catalogue.client.dto;

import java.util.List;

/**
 * DTO distant representant le profil public d'un prestataire retourne par provider-service.
 */
public record ProviderPublicProfileDto(
        Long id,
        Long userId,
        String professionalName,
        String description,
        Integer experienceYears,
        String status,
        List<String> skills,
        List<String> serviceZones
) {}
