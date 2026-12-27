package com.awd.monolith.user.security;

import com.awd.monolith.user.entity.Role;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Converts a verified Keycloak JWT into a Spring Security authentication carrying {@link UserPrincipal}.
 */
@Component
public class KeycloakJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long userId = extractUserId(jwt);
        String email = extractEmail(jwt);
        Role role = extractRole(jwt);

        UserPrincipal principal = new UserPrincipal(userId, email, role);
        var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
        return new UsernamePasswordAuthenticationToken(principal, jwt, authorities);
    }

    public Long extractUserId(Jwt jwt) {
        Object rawId = jwt.getClaim("id");
        if (rawId == null) {
            throw new BadCredentialsException("Missing 'id' claim in Keycloak JWT");
        }
        if (rawId instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(rawId).trim());
        } catch (NumberFormatException ex) {
            throw new BadCredentialsException("Invalid 'id' claim in Keycloak JWT", ex);
        }
    }

    public String extractEmail(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        if (email != null && !email.isBlank()) {
            return email;
        }
        String preferredUsername = jwt.getClaimAsString("preferred_username");
        if (preferredUsername != null && !preferredUsername.isBlank()) {
            return preferredUsername;
        }
        return jwt.getSubject();
    }

    public Role extractRole(Jwt jwt) {
        String directRole = jwt.getClaimAsString("role");
        Role parsed = tryParseRole(directRole);
        if (parsed != null) {
            return parsed;
        }

        Object realmAccess = jwt.getClaim("realm_access");
        if (realmAccess instanceof Map<?, ?> map && map.get("roles") instanceof Collection<?> roles) {
            for (Object candidate : roles) {
                Role fromRealm = tryParseRole(candidate != null ? String.valueOf(candidate) : null);
                if (fromRealm != null) {
                    return fromRealm;
                }
            }
        }
        throw new BadCredentialsException("Missing application role claim in Keycloak JWT");
    }

    private Role tryParseRole(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith("ROLE_")) {
            normalized = normalized.substring("ROLE_".length());
        }
        try {
            return Role.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}
