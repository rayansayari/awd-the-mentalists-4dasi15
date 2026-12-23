package com.awd.provider.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Corps de POST /api/providers pour creer un profil prestataire lie a un utilisateur PROVIDER. */
public record ProviderCreateRequest(
        @NotNull(message = "userId est obligatoire") Long userId,
        @Size(max = 1000) String description,
        @Min(value = 0, message = "experienceYears doit etre >= 0") Integer experienceYears
) {}
