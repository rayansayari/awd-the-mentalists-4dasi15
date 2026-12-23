package com.awd.provider.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParserBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Validation locale des jetons JWT emis par le User Service :
 * verification de signature HMAC, expiration, issuer (si configure) et extraction des claims.
 */
@Service
public class ProviderJwtService {

    private final SecretKey signingKey;
    private final String expectedIssuer;

    public ProviderJwtService(
            @Value("${jwt.secret}") String secret,
            @Value("${jwt.issuer:}") String expectedIssuer
    ) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("La propriete jwt.secret (JWT_SECRET) doit etre configuree");
        }
        this.signingKey = buildKey(secret.trim());
        this.expectedIssuer = (expectedIssuer == null || expectedIssuer.isBlank()) ? null : expectedIssuer.trim();
    }

    public Claims extractAndValidateClaims(String token) {
        JwtParserBuilder parserBuilder = Jwts.parser().verifyWith(signingKey);
        if (expectedIssuer != null) {
            parserBuilder.requireIssuer(expectedIssuer);
        }
        return parserBuilder.build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public Long extractUserId(Claims claims) {
        Object rawId = claims.get("id");
        if (rawId == null) {
            throw new IllegalArgumentException("Claim id manquant dans le jeton JWT");
        }
        long id;
        if (rawId instanceof Number number) {
            id = number.longValue();
        } else {
            id = Long.parseLong(String.valueOf(rawId));
        }
        if (id <= 0) {
            throw new IllegalArgumentException("Claim id invalide dans le jeton JWT");
        }
        return id;
    }

    public String extractEmail(Claims claims) {
        String email = claims.get("email", String.class);
        return (email != null && !email.isBlank()) ? email : claims.getSubject();
    }

    public Set<String> extractRoles(Claims claims) {
        Set<String> normalized = new LinkedHashSet<>();
        addRoleValue(normalized, claims.get("role"));
        addRoleValue(normalized, claims.get("roles"));
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Claim role manquant dans le jeton JWT");
        }
        return Set.copyOf(normalized);
    }

    private void addRoleValue(Set<String> target, Object raw) {
        if (raw == null) {
            return;
        }
        if (raw instanceof Collection<?> items) {
            for (Object item : items) {
                addSingleRole(target, item);
            }
            return;
        }
        if (raw instanceof String str) {
            for (String part : str.split(",")) {
                addSingleRole(target, part);
            }
            return;
        }
        addSingleRole(target, raw);
    }

    private void addSingleRole(Set<String> target, Object raw) {
        if (raw == null) {
            return;
        }
        String role = String.valueOf(raw).trim().toUpperCase(Locale.ROOT);
        if (role.startsWith("ROLE_")) {
            role = role.substring("ROLE_".length());
        }
        if (!role.isBlank()) {
            target.add(role);
        }
    }

    private SecretKey buildKey(String secret) {
        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(secret);
        } catch (IllegalArgumentException ex) {
            keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
