package com.awd.provider.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Convertit un jeton JWT Keycloak verifie en Authentication portant {@link AuthenticatedUserPrincipal}.
 */
@Component
public class KeycloakJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final Set<String> KNOWN_ROLES = Set.of("CLIENT", "PROVIDER", "ADMIN");

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long userId = extractUserId(jwt);
        String email = extractEmail(jwt);
        Set<String> roles = extractRoles(jwt);

        AuthenticatedUserPrincipal principal = new AuthenticatedUserPrincipal(userId, email, roles);
        List<SimpleGrantedAuthority> authorities = roles.stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();

        return new UsernamePasswordAuthenticationToken(principal, jwt, authorities);
    }

    public Long extractUserId(Jwt jwt) {
        Object rawId = jwt.getClaim("id");
        if (rawId == null) {
            throw new BadCredentialsException("Claim id manquant dans le jeton JWT");
        }
        long id;
        if (rawId instanceof Number number) {
            id = number.longValue();
        } else {
            try {
                id = Long.parseLong(String.valueOf(rawId).trim());
            } catch (NumberFormatException ex) {
                throw new BadCredentialsException("Claim id invalide dans le jeton JWT", ex);
            }
        }
        if (id <= 0) {
            throw new BadCredentialsException("Claim id invalide dans le jeton JWT");
        }
        return id;
    }

    public String extractEmail(Jwt jwt) {
        String email = jwt.getClaimAsString("email");
        if (email != null && !email.isBlank()) {
            return email;
        }
        String preferred = jwt.getClaimAsString("preferred_username");
        return (preferred != null && !preferred.isBlank()) ? preferred : jwt.getSubject();
    }

    public Set<String> extractRoles(Jwt jwt) {
        Set<String> normalized = new LinkedHashSet<>();
        addRoleValue(normalized, jwt.getClaim("role"), false);
        addRoleValue(normalized, jwt.getClaim("roles"), false);

        Object realmAccess = jwt.getClaim("realm_access");
        if (realmAccess instanceof Map<?, ?> map) {
            addRoleValue(normalized, map.get("roles"), true);
        }

        if (normalized.isEmpty()) {
            throw new BadCredentialsException("Claim role manquant dans le jeton JWT");
        }
        return Set.copyOf(normalized);
    }

    private void addRoleValue(Set<String> target, Object raw, boolean onlyKnownRoles) {
        if (raw == null) {
            return;
        }
        if (raw instanceof Collection<?> items) {
            for (Object item : items) {
                addSingleRole(target, item, onlyKnownRoles);
            }
            return;
        }
        if (raw instanceof String str) {
            for (String part : str.split(",")) {
                addSingleRole(target, part, onlyKnownRoles);
            }
            return;
        }
        addSingleRole(target, raw, onlyKnownRoles);
    }

    private void addSingleRole(Set<String> target, Object raw, boolean onlyKnownRoles) {
        if (raw == null) {
            return;
        }
        String role = String.valueOf(raw).trim().toUpperCase(Locale.ROOT);
        if (role.startsWith("ROLE_")) {
            role = role.substring("ROLE_".length());
        }
        if (!role.isBlank() && (!onlyKnownRoles || KNOWN_ROLES.contains(role))) {
            target.add(role);
        }
    }
}
