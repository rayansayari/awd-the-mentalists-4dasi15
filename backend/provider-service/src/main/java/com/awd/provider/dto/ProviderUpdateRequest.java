package com.awd.provider.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Corps de PUT /api/providers/{id}.
 * Seules les donnees propres au profil prestataire sont modifiables ici ;
 * nom, prenom, email, image se modifient dans le User Service. Le statut passe par PATCH activate/suspend.
 */
public record ProviderUpdateRequest(
        @Size(max = 1000) String description,
        @Min(value = 0, message = "experienceYears doit etre >= 0") Integer experienceYears
) {}
