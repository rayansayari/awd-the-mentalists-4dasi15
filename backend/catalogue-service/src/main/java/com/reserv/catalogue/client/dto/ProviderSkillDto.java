package com.reserv.catalogue.client.dto;

/**
 * DTO distant representant une competence exposee par provider-service.
 */
public record ProviderSkillDto(
        Long id,
        String name,
        String description
) {}
