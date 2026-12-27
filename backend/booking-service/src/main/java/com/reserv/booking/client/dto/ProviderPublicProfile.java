package com.reserv.booking.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Identité publique d'un prestataire renvoyée par le Provider Service (GET /api/providers/{id}/public-profile).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProviderPublicProfile(Long id, String professionalName) {
}
