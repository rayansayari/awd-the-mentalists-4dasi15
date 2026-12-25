package com.awd.provider;

import com.awd.provider.security.ProviderJwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.IncorrectClaimException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MissingClaimException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProviderJwtServiceUnitTest {

    @Test
    void validatesSignatureExpirationIssuerAndExtractsUserIdAndRoles() {
        ProviderJwtService jwtService = new ProviderJwtService(JwtTestSupport.TEST_SECRET_BASE64, "");

        String valid = JwtTestSupport.token(42L, "sami@servicehub.tn", "PROVIDER");
        Claims claims = jwtService.extractAndValidateClaims(valid);

        assertThat(jwtService.extractUserId(claims)).isEqualTo(42L);
        assertThat(jwtService.extractEmail(claims)).isEqualTo("sami@servicehub.tn");
        assertThat(jwtService.extractRoles(claims)).containsExactly("PROVIDER");
    }

    @Test
    void rejectsExpiredWrongSignatureAndWrongIssuerTokens() {
        ProviderJwtService noIssuerService = new ProviderJwtService(JwtTestSupport.TEST_SECRET_BASE64, "");

        String expired = JwtTestSupport.expiredToken(42L, "sami@servicehub.tn", "PROVIDER");
        assertThatThrownBy(() -> noIssuerService.extractAndValidateClaims(expired))
                .isInstanceOf(ExpiredJwtException.class);

        SecretKey otherKey = Jwts.SIG.HS256.key().build();
        String forged = JwtTestSupport.tokenWithKey(otherKey, 42L, "sami@servicehub.tn", "ADMIN", 60_000L, null);
        assertThatThrownBy(() -> noIssuerService.extractAndValidateClaims(forged))
                .isInstanceOf(SignatureException.class);

        ProviderJwtService issuerService = new ProviderJwtService(JwtTestSupport.TEST_SECRET_BASE64, "user-service");
        String missingIssuer = JwtTestSupport.tokenWithKey(JwtTestSupport.TEST_KEY, 42L, "sami@servicehub.tn", "ADMIN", 60_000L, null);
        assertThatThrownBy(() -> issuerService.extractAndValidateClaims(missingIssuer))
                .isInstanceOf(MissingClaimException.class);

        String wrongIssuer = JwtTestSupport.tokenWithKey(JwtTestSupport.TEST_KEY, 42L, "sami@servicehub.tn", "ADMIN", 60_000L, "other");
        assertThatThrownBy(() -> issuerService.extractAndValidateClaims(wrongIssuer))
                .isInstanceOf(IncorrectClaimException.class);

        String matchingIssuer = JwtTestSupport.tokenWithKey(JwtTestSupport.TEST_KEY, 42L, "sami@servicehub.tn", "ADMIN", 60_000L, "user-service");
        assertThat(issuerService.extractAndValidateClaims(matchingIssuer).getIssuer()).isEqualTo("user-service");
    }

    @Test
    void failsFastWhenJwtSecretIsBlank() {
        assertThatThrownBy(() -> new ProviderJwtService("   ", ""))
                .isInstanceOf(IllegalStateException.class);
    }
}
