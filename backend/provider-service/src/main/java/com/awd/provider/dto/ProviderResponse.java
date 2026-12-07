package com.awd.provider.dto;

import com.awd.provider.enums.ProviderStatus;
import java.time.LocalDateTime;

/**
 * Profil prestataire. firstName, lastName, email et imageUrl proviennent du User Service
 * (null si le User Service est injoignable ou refuse l'acces).
 */
public record ProviderResponse(
        Long id, Long userId, String firstName, String lastName, String email, String imageUrl,
        String description, Integer experienceYears, ProviderStatus status,
        LocalDateTime createdAt, LocalDateTime updatedAt
) {}
