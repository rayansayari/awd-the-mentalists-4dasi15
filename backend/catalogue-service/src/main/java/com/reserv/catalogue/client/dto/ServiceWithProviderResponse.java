package com.reserv.catalogue.client.dto;

import com.reserv.catalogue.dto.ServiceResponse;

/**
 * Reponse enrichie combinant une prestation du catalogue (BD locale)
 * et le profil public d'un prestataire recupere en synchrone via OpenFeign.
 */
public record ServiceWithProviderResponse(
        ServiceResponse service,
        ProviderPublicProfileDto provider
) {}
