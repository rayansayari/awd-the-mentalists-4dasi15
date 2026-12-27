package com.awd.monolith.notification.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Converts a verified Keycloak JWT into an Authentication whose name is the numeric user id.
 */
@Component
public class KeycloakJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final Set<String> KNOWN_ROLES = Set.of("CLIENT", "PROVIDER", "ADMIN");

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        String userId = extractUserId(jwt);
        String role = extractRole(jwt);

        return new UsernamePasswordAuthenticationToken(
                userId, jwt, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    private String extractUserId(Jwt jwt) {
        Object rawId = jwt.getClaim("id");
        if (rawId == null) {
            throw new BadCredentialsException("Missing 'id' claim in Keycloak JWT");
        }
        String value = String.valueOf(rawId).trim();
        if (value.isBlank()) {
            throw new BadCredentialsException("Blank 'id' claim in Keycloak JWT");
        }
        return value;
    }

    private String extractRole(Jwt jwt) {
        String direct = normalizeRole(jwt.getClaimAsString("role"));
        if (direct != null) {
            return direct;
        }
        Object realmAccess = jwt.getClaim("realm_access");
        if (realmAccess instanceof Map<?, ?> map && map.get("roles") instanceof Collection<?> roles) {
            for (Object candidate : roles) {
                String parsed = normalizeRole(candidate != null ? String.valueOf(candidate) : null);
                if (parsed != null && KNOWN_ROLES.contains(parsed)) {
                    return parsed;
                }
            }
        }
        throw new BadCredentialsException("Missing role claim in Keycloak JWT");
    }

    private String normalizeRole(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String role = raw.trim().toUpperCase(Locale.ROOT);
        if (role.startsWith("ROLE_")) {
            role = role.substring("ROLE_".length());
        }
        return role.isBlank() ? null : role;
    }
}
