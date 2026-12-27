package com.reserv.payment.security;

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
 * Convertit un jeton JWT Keycloak vérifié en Authentication portant {@link AuthenticatedUser}.
 */
@Component
public class KeycloakJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final Set<String> KNOWN_ROLES = Set.of("CLIENT", "PROVIDER", "ADMIN");

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long userId = extractUserId(jwt);
        String role = extractRole(jwt);

        AuthenticatedUser user = new AuthenticatedUser(userId, role, BEARER_PREFIX + jwt.getTokenValue());
        return new UsernamePasswordAuthenticationToken(
                user, jwt, List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    private Long extractUserId(Jwt jwt) {
        Object rawId = jwt.getClaim("id");
        if (rawId instanceof Number number) {
            return number.longValue();
        }
        if (rawId != null) {
            try {
                return Long.parseLong(String.valueOf(rawId).trim());
            } catch (NumberFormatException ignored) {
                // handled below
            }
        }
        throw new BadCredentialsException("Claim id manquant ou invalide");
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
        throw new BadCredentialsException("Claim role manquant");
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
