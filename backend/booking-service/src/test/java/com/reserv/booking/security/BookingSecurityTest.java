package com.reserv.booking.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.reserv.booking.client.ProviderClient;
import com.reserv.booking.client.dto.ProviderBookingInfo;
import com.reserv.booking.controller.BookingController;
import com.reserv.booking.entity.Booking;
import com.reserv.booking.entity.BookingStatus;
import com.reserv.booking.exception.GlobalExceptionHandler;
import com.reserv.booking.repository.BookingRepository;
import com.reserv.booking.service.BookingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Réservation 1 : client 7, fiche prestataire 15 (compte utilisateur 50).
 */
@WebMvcTest(controllers = BookingController.class)
@ContextConfiguration(classes = {BookingController.class, GlobalExceptionHandler.class,
        SecurityConfig.class, KeycloakJwtAuthenticationConverter.class, BookingAccess.class,
        BookingSecurityTest.TestJwtConfig.class})
class BookingSecurityTest {

    private static final KeyPair KEY_PAIR = generateKeyPair();
    private static final KeyPair OTHER_KEY_PAIR = generateKeyPair();

    @TestConfiguration
    static class TestJwtConfig {
        @Bean
        JwtDecoder jwtDecoder() {
            return NimbusJwtDecoder.withPublicKey((RSAPublicKey) KEY_PAIR.getPublic()).build();
        }
    }

    private static KeyPair generateKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static RequestPostProcessor as(long id, String role) {
        return token(id, role, KEY_PAIR, 60_000);
    }

    private static RequestPostProcessor token(long id, String role, KeyPair keyPair, long validityMs) {
        try {
            JWTClaimsSet claims = new JWTClaimsSet.Builder()
                    .subject("user" + id + "@example.com")
                    .claim("id", id)
                    .claim("role", role)
                    .claim("realm_access", Map.of("roles", List.of(role)))
                    .expirationTime(new Date(System.currentTimeMillis() + validityMs))
                    .build();
            SignedJWT signedJWT = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
            signedJWT.sign(new RSASSASigner((RSAPrivateKey) keyPair.getPrivate()));
            String jwt = signedJWT.serialize();
            return request -> {
                request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + jwt);
                return request;
            };
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    @Autowired
    private MockMvc mvc;

    @MockBean
    private BookingService bookingService;

    @MockBean
    private BookingRepository bookingRepository;

    @MockBean
    private ProviderClient providerClient;

    @BeforeEach
    void setUp() {
        when(bookingRepository.findById(1L)).thenReturn(Optional.of(
                Booking.builder().id(1L).clientId(7L).providerId(15L).status(BookingStatus.PENDING).build()));
        when(providerClient.findBookingInfo(15L)).thenReturn(Optional.of(
                ProviderBookingInfo.builder().id(15L).userId(50L).build()));
    }

    private void expect(int status, MockHttpServletRequestBuilder request, RequestPostProcessor user) throws Exception {
        mvc.perform(request.with(user)).andExpect(status().is(status));
    }

    @Test
    @DisplayName("Sans jeton, jeton expiré ou mal signé -> 401")
    void rejectsMissingOrInvalidToken() throws Exception {
        mvc.perform(get("/api/bookings/1")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentification requise"));
        expect(401, get("/api/bookings/1"), token(7, "CLIENT", KEY_PAIR, -65_000));
        expect(401, get("/api/bookings/1"), token(7, "ADMIN", OTHER_KEY_PAIR, 60_000));
    }

    @Test
    @DisplayName("Liste complète : ADMIN seulement")
    void onlyAdminListsEverything() throws Exception {
        expect(200, get("/api/bookings"), as(1, "ADMIN"));
        expect(403, get("/api/bookings"), as(7, "CLIENT"));
        expect(403, get("/api/bookings"), as(50, "PROVIDER"));
    }

    @Test
    @DisplayName("Une réservation est visible par son client, son prestataire et l'ADMIN")
    void bookingVisibleToItsParties() throws Exception {
        expect(200, get("/api/bookings/1"), as(7, "CLIENT"));
        expect(200, get("/api/bookings/1"), as(50, "PROVIDER"));
        expect(200, get("/api/bookings/1"), as(1, "ADMIN"));
        expect(403, get("/api/bookings/1"), as(8, "CLIENT"));
        expect(403, get("/api/bookings/1"), as(51, "PROVIDER"));
        expect(403, get("/api/bookings/1"), as(15, "PROVIDER"));
        expect(403, patch("/api/bookings/1/cancel"), as(8, "CLIENT"));
    }

    @Test
    @DisplayName("Listes et plannings : chacun les siens")
    void listsAreRestrictedToTheirOwner() throws Exception {
        for (String suffix : new String[]{"", "/planning"}) {
            expect(200, get("/api/bookings/client/7" + suffix), as(7, "CLIENT"));
            expect(403, get("/api/bookings/client/7" + suffix), as(8, "CLIENT"));
            expect(200, get("/api/bookings/provider/15" + suffix), as(50, "PROVIDER"));
            expect(403, get("/api/bookings/provider/15" + suffix), as(51, "PROVIDER"));
            expect(403, get("/api/bookings/provider/15" + suffix), as(7, "CLIENT"));
        }
    }

    @Test
    @DisplayName("On ne réserve que pour soi-même")
    void createsOnlyForOneself() throws Exception {
        String body = """
                {"clientId":7,"providerId":15,"serviceId":3,"bookingDate":"%s","startTime":"10:00","endTime":"11:00"}
                """.formatted(LocalDate.now().plusDays(1));

        expect(403, post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(body), as(8, "CLIENT"));
        verify(bookingService, never()).createBooking(any());
        expect(201, post("/api/bookings").contentType(MediaType.APPLICATION_JSON).content(body), as(7, "CLIENT"));
    }

    @Test
    @DisplayName("Le client ne peut ni confirmer sans payer, ni terminer sa réservation")
    void clientCannotConfirmOrComplete() throws Exception {
        expect(200, update(null), as(7, "CLIENT"));
        expect(200, update("CANCELLED"), as(7, "CLIENT"));
        expect(403, update("CONFIRMED"), as(7, "CLIENT"));
        expect(403, update("COMPLETED"), as(7, "CLIENT"));
        expect(200, update("CONFIRMED"), as(50, "PROVIDER"));
        expect(403, patch("/api/bookings/1/complete"), as(7, "CLIENT"));
        verify(bookingService, never()).completeBooking(anyLong());
        expect(200, patch("/api/bookings/1/complete"), as(50, "PROVIDER"));
    }

    private MockHttpServletRequestBuilder update(String status) {
        return put("/api/bookings/1").contentType(MediaType.APPLICATION_JSON).content("""
                {"bookingDate":"%s","startTime":"10:00","endTime":"11:00","status":%s}
                """.formatted(LocalDate.now().plusDays(1), status == null ? "null" : '"' + status + '"'));
    }
}
