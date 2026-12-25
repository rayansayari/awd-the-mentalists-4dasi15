package com.awd.provider.security;

import java.util.Set;

/** Identite authentifiee extraite localement du jeton JWT valide. */
public record AuthenticatedUserPrincipal(
        Long userId,
        String email,
        Set<String> roles
) {
    public boolean hasRole(String role) {
        return role != null && roles != null && roles.contains(role.toUpperCase());
    }
}
