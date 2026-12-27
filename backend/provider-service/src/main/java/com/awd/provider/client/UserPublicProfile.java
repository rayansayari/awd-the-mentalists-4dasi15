package com.awd.provider.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Identite publique d'un professionnel (GET /api/v1/users/public-profiles). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UserPublicProfile(Long id, String name, String lastname) {}
