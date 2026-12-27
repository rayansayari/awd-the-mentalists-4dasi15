package com.reserv.review.security;

/**
 * Identité de l'utilisateur authentifié extraite du jeton JWT Keycloak.
 */
public record AuthenticatedUser(Long id, String role) {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
