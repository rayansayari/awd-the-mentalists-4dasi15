package com.awd.monolith.user.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.awd.monolith.user.entity.Role;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;

class KeycloakJwtAuthenticationConverterTest {

    private final KeycloakJwtAuthenticationConverter converter = new KeycloakJwtAuthenticationConverter();

    @Test
    void convertsDirectClaimsIntoUserPrincipalAndAuthority() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("kc-uuid")
                .claim("id", 42L)
                .claim("email", "alice@example.com")
                .claim("role", "PROVIDER")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        AbstractAuthenticationToken auth = converter.convert(jwt);
        assertThat(auth).isNotNull();
        assertThat(auth.getPrincipal()).isEqualTo(new UserPrincipal(42L, "alice@example.com", Role.PROVIDER));
        assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_PROVIDER");
    }

    @Test
    void fallsBackToRealmAccessRolesWhenRoleClaimAbsent() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("kc-uuid")
                .claim("id", "7")
                .claim("preferred_username", "admin@example.com")
                .claim("realm_access", Map.of("roles", List.of("default-roles-servicehub", "ADMIN")))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        AbstractAuthenticationToken auth = converter.convert(jwt);
        assertThat(auth.getPrincipal()).isEqualTo(new UserPrincipal(7L, "admin@example.com", Role.ADMIN));
        assertThat(auth.getAuthorities()).extracting("authority").containsExactly("ROLE_ADMIN");
    }

    @Test
    void rejectsJwtWithoutIdClaim() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("kc-uuid")
                .claim("role", "CLIENT")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        assertThatThrownBy(() -> converter.convert(jwt)).isInstanceOf(BadCredentialsException.class);
    }
}
