package com.reserv.payment.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.reserv.payment.controller.PaymentController;
import com.reserv.payment.dto.BookingDto;
import com.reserv.payment.entity.Payment;
import com.reserv.payment.exception.GlobalExceptionHandler;
import com.reserv.payment.feignClient.BookingClient;
import com.reserv.payment.repository.PaymentRepository;
import com.reserv.payment.service.PaymentService;
import feign.FeignException;
import feign.Request;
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
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Paiement 1 : réservation 101 du client 7.
 */
@WebMvcTest(controllers = PaymentController.class)
@ContextConfiguration(classes = {PaymentController.class, GlobalExceptionHandler.class,
        SecurityConfig.class, KeycloakJwtAuthenticationConverter.class, PaymentAccess.class,
        PaymentSecurityTest.TestJwtConfig.class})
class PaymentSecurityTest {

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
    private PaymentService paymentService;

    @MockBean
    private PaymentRepository paymentRepository;

    @MockBean
    private BookingClient bookingClient;

    @BeforeEach
    void setUp() {
        Payment payment = Payment.builder().id(1L).bookingId(101L).clientId(7L).providerId(12L).build();
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));
        when(paymentRepository.findByBookingId(101L)).thenReturn(Optional.of(payment));
    }

    private void expect(int status, MockHttpServletRequestBuilder request, RequestPostProcessor user) throws Exception {
        mvc.perform(request.with(user)).andExpect(status().is(status));
    }

    @Test
    @DisplayName("Sans jeton, jeton expiré ou mal signé -> 401")
    void rejectsMissingOrInvalidToken() throws Exception {
        mvc.perform(get("/api/payments/1")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Authentification requise"));
        expect(401, get("/api/payments/1"), token(7, "CLIENT", KEY_PAIR, -65_000));
        expect(401, get("/api/payments/1"), token(7, "ADMIN", OTHER_KEY_PAIR, 60_000));
    }

    @Test
    @DisplayName("Liste complète : ADMIN seulement ; historique : le client lui-même")
    void listsAreRestricted() throws Exception {
        expect(200, get("/api/payments"), as(1, "ADMIN"));
        expect(403, get("/api/payments"), as(7, "CLIENT"));
        expect(200, get("/api/payments/client/7"), as(7, "CLIENT"));
        expect(403, get("/api/payments/client/7"), as(8, "CLIENT"));
    }

    @Test
    @DisplayName("Paiement, facture et remboursements : illisibles pour un autre client")
    void paymentHiddenFromOtherClients() throws Exception {
        for (String path : new String[]{"/1", "/1/invoice", "/1/refunds", "/booking/101"}) {
            expect(200, get("/api/payments" + path), as(7, "CLIENT"));
            expect(200, get("/api/payments" + path), as(1, "ADMIN"));
            expect(403, get("/api/payments" + path), as(8, "CLIENT"));
        }
    }

    @Test
    @DisplayName("Le prestataire lit le paiement si booking-service lui montre la réservation, sinon 403 ; en panne 503")
    void providerAccessIsCheckedByBookingService() throws Exception {
        when(bookingClient.findById(anyString(), eq(101L)))
                .thenReturn(new BookingDto(101L, 7L, 12L, 3L, null, "CONFIRMED"))
                .thenThrow(new FeignException.Forbidden("403",
                        Request.create(Request.HttpMethod.GET, "/", Map.of(), null, null, null), null, null))
                .thenReturn(new BookingDto(101L, null, null, null, null, null));

        expect(200, get("/api/payments/1"), as(50, "PROVIDER"));
        expect(403, get("/api/payments/1"), as(51, "PROVIDER"));
        expect(503, get("/api/payments/1"), as(50, "PROVIDER"));
    }

    @Test
    @DisplayName("Rembourser, modifier ou supprimer : le client du paiement ou l'ADMIN")
    void onlyOwnerManagesPayment() throws Exception {
        String update = "{\"amount\":30,\"method\":\"CARD\"}";
        for (RequestPostProcessor other : new RequestPostProcessor[]{as(8, "CLIENT"), as(50, "PROVIDER")}) {
            expect(403, post("/api/payments/1/refund"), other);
            expect(403, put("/api/payments/1").contentType(MediaType.APPLICATION_JSON).content(update), other);
            expect(403, delete("/api/payments/1"), other);
        }
        verify(paymentService, never()).refundPayment(any(), any());
        expect(201, post("/api/payments/1/refund"), as(7, "CLIENT"));
        expect(204, delete("/api/payments/1"), as(1, "ADMIN"));
    }

    @Test
    @DisplayName("Le jeton est relayé au service pour vérifier la réservation")
    void createPassesTheAuthenticatedUser() throws Exception {
        expect(201, post("/api/payments").contentType(MediaType.APPLICATION_JSON).content("""
                {"bookingId":101,"clientId":7,"providerId":12,"amount":25,"currency":"TND","method":"CARD","idempotencyKey":"k"}
                """), as(7, "CLIENT"));

        verify(paymentService).createPayment(any(), argThat(user ->
                user.id() == 7L && user.authorization().startsWith("Bearer ey")));
    }
}
