package com.awd.monolith.user.dto;

public record KeycloakTokenResponse(
        String accessToken,
        String refreshToken,
        long expiresIn
) {
}
