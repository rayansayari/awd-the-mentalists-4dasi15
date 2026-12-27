package com.reserv.booking.security;

/**
 * Identité extraite du JWT.
 */
public record AuthenticatedUser(Long id, String role) {

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    public boolean isProvider() {
        return "PROVIDER".equals(role);
    }
}
