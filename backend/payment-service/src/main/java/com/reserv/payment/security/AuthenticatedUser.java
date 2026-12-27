package com.reserv.payment.security;

/**
 * Identité extraite du JWT. {@code authorization} est l'en-tête à relayer à booking-service.
 */
public record AuthenticatedUser(Long id, String role, String authorization) {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean isProvider() {
        return "PROVIDER".equals(role);
    }

    /** Le jeton ne doit pas apparaître dans les logs. */
    @Override
    public String toString() {
        return "AuthenticatedUser[id=" + id + ", role=" + role + "]";
    }
}
