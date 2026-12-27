package com.awd.provider;

import com.awd.provider.security.AuthenticatedUserPrincipal;
import com.awd.provider.security.KeycloakJwtAuthenticationConverter;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.security.KeyPair;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProviderJwtServiceUnitTest {

    private final KeycloakJwtAuthenticationConverter converter = new KeycloakJwtAuthenticationConverter();

    @Test
    void validatesRs256SignatureExpirationAndExtractsUserIdAndRoles() {
        String valid = JwtTestSupport.token(42L, "sami@servicehub.tn", "PROVIDER");
        Jwt jwt = JwtTestSupport.TEST_JWT_DECODER.decode(valid);

        AbstractAuthenticationToken auth = converter.convert(jwt);
        assertThat(auth).isNotNull();
        AuthenticatedUserPrincipal principal = (AuthenticatedUserPrincipal) auth.getPrincipal();
        assertThat(principal.userId()).isEqualTo(42L);
        assertThat(principal.email()).isEqualTo("sami@servicehub.tn");
        assertThat(principal.roles()).containsExactly("PROVIDER");
        assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_PROVIDER");
    }

    @Test
    void rejectsExpiredWrongSignatureAndWrongIssuerTokens() {
        String expired = JwtTestSupport.expiredToken(42L, "sami@servicehub.tn", "PROVIDER");
        assertThatThrownBy(() -> JwtTestSupport.TEST_JWT_DECODER.decode(expired))
                .isInstanceOf(JwtException.class);

        KeyPair otherKeyPair = JwtTestSupport.generateRsaKeyPair();
        String forged = JwtTestSupport.tokenWithKeyPair(otherKeyPair, 42L, "sami@servicehub.tn", "ADMIN", 60_000L, null);
        assertThatThrownBy(() -> JwtTestSupport.TEST_JWT_DECODER.decode(forged))
                .isInstanceOf(JwtException.class);

        NimbusJwtDecoder issuerDecoder = NimbusJwtDecoder
                .withPublicKey((RSAPublicKey) JwtTestSupport.TEST_KEY_PAIR.getPublic())
                .build();
        issuerDecoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("http://keycloak:8080/realms/servicehub"));

        String wrongIssuer = JwtTestSupport.tokenWithKeyPair(
                JwtTestSupport.TEST_KEY_PAIR, 42L, "sami@servicehub.tn", "ADMIN", 60_000L, "other");
        assertThatThrownBy(() -> issuerDecoder.decode(wrongIssuer))
                .isInstanceOf(JwtException.class);

        String matchingIssuer = JwtTestSupport.tokenWithKeyPair(
                JwtTestSupport.TEST_KEY_PAIR, 42L, "sami@servicehub.tn", "ADMIN", 60_000L, "http://keycloak:8080/realms/servicehub");
        Jwt decoded = issuerDecoder.decode(matchingIssuer);
        assertThat(decoded.getIssuer().toString()).isEqualTo("http://keycloak:8080/realms/servicehub");
    }

    @Test
    void supportsRealmAccessRolesAndRejectsMissingId() {
        Jwt realmRoleOnly = Jwt.withTokenValue("tok")
                .header("alg", "RS256")
                .subject("sami@servicehub.tn")
                .claim("id", 42L)
                .claim("realm_access", Map.of("roles", List.of("offline_access", "PROVIDER")))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        AbstractAuthenticationToken auth = converter.convert(realmRoleOnly);
        AuthenticatedUserPrincipal principal = (AuthenticatedUserPrincipal) auth.getPrincipal();
        assertThat(principal.roles()).containsExactly("PROVIDER");

        Jwt missingId = Jwt.withTokenValue("tok")
                .header("alg", "RS256")
                .subject("sami@servicehub.tn")
                .claim("role", "PROVIDER")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
        assertThatThrownBy(() -> converter.convert(missingId))
                .isInstanceOf(BadCredentialsException.class);
    }
}
