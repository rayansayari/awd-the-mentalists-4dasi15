package com.awd.provider;

import io.jsonwebtoken.Jwts;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;

/**
 * Genere des jetons JWT ephemeres pour les tests sans jamais stocker de secret code en dur.
 */
final class JwtTestSupport {

    static final SecretKey TEST_KEY = Jwts.SIG.HS256.key().build();
    static final String TEST_SECRET_BASE64 = Base64.getEncoder().encodeToString(TEST_KEY.getEncoded());

    private JwtTestSupport() {}

    static String token(Long userId, String email, String role) {
        return token(TEST_KEY, userId, email, role, 300_000L, null);
    }

    static String expiredToken(Long userId, String email, String role) {
        return token(TEST_KEY, userId, email, role, -60_000L, null);
    }

    static String tokenWithKey(SecretKey key, Long userId, String email, String role, long ttlMs, String issuer) {
        return token(key, userId, email, role, ttlMs, issuer);
    }

    private static String token(SecretKey key, Long userId, String email, String role, long ttlMs, String issuer) {
        long nowMs = System.currentTimeMillis();
        var builder = Jwts.builder()
                .subject(email)
                .claim("id", userId)
                .claim("email", email)
                .claim("role", role)
                .issuedAt(new Date(nowMs))
                .expiration(new Date(nowMs + ttlMs))
                .signWith(key);
        if (issuer != null) {
            builder.issuer(issuer);
        }
        return builder.compact();
    }
}
