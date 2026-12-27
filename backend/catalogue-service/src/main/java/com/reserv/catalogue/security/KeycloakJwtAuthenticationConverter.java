package com.reserv.catalogue.security;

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

/**
 * Convertit un JWT Keycloak verifie en Authentication portant {@link UserPrincipal}.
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

    private Long extractUserId(Jwt jwt) {
        Object rawId = jwt.getClaim("id");
        if (rawId == null) {
            throw new BadCredentialsException("Claim 'id' manquant dans le jeton JWT");
        }
        if (rawId instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(rawId).trim());
        } catch (NumberFormatException ex) {
            throw new BadCredentialsException("Claim 'id' invalide dans le jeton JWT", ex);
        }
    }

    private String extractEmail(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        if (email != null && !email.isBlank()) {
            return email;
        }
        String preferred = jwt.getClaimAsString("preferred_username");
        return (preferred != null && !preferred.isBlank()) ? preferred : jwt.getSubject();
    }

    private Role extractRole(Jwt jwt) {
        Role direct = tryParseRole(jwt.getClaimAsString("role"));
        if (direct != null) {
            return direct;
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
        throw new BadCredentialsException("Claim role manquant dans le jeton JWT");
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
