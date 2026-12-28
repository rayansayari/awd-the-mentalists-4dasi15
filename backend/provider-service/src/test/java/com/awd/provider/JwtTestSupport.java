package com.awd.provider;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * Genere des jetons JWT RS256 ephemeres (comme Keycloak) pour les tests.
 */
final class JwtTestSupport {

    static final KeyPair TEST_KEY_PAIR = generateRsaKeyPair();
    static final JwtDecoder TEST_JWT_DECODER =
            NimbusJwtDecoder.withPublicKey((RSAPublicKey) TEST_KEY_PAIR.getPublic()).build();

    private JwtTestSupport() {}

    static KeyPair generateRsaKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to generate RSA key pair for tests", ex);
        }
    }

    static String token(Long userId, String email, String role) {
        return token(TEST_KEY_PAIR, userId, email, role, 300_000L, null);
    }

    static String expiredToken(Long userId, String email, String role) {
        return token(TEST_KEY_PAIR, userId, email, role, -60_000L, null);
    }

    static String tokenWithKeyPair(KeyPair keyPair, Long userId, String email, String role, long ttlMs, String issuer) {
        return token(keyPair, userId, email, role, ttlMs, issuer);
    }

    private static String token(KeyPair keyPair, Long userId, String email, String role, long ttlMs, String issuer) {
        try {
            long nowMs = System.currentTimeMillis();
            JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                    .subject(email)
                    .claim("id", userId)
                    .claim("email", email)
                    .claim("role", role)
                    .claim("realm_access", Map.of("roles", List.of(role)))
                    .issueTime(new Date(nowMs))
                    .expirationTime(new Date(nowMs + ttlMs));
            if (issuer != null) {
                claims.issuer(issuer);
            }
            SignedJWT signedJWT = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims.build());
            signedJWT.sign(new RSASSASigner((RSAPrivateKey) keyPair.getPrivate()));
            return signedJWT.serialize();
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to sign test JWT", ex);
        }
    }
}
