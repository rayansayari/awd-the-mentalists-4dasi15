package com.reserv.catalogue.client.dto;

import java.time.Instant;

/**
 * DTO distant representant un utilisateur retourne par user-service.
 */
public record UserDto(
        Long id,
        String name,
        String lastname,
        String email,
        String role,
        String imageUrl,
        Instant createdAt,
        Instant updatedAt
) {}
