package com.awd.monolith.notification.security;

import com.awd.monolith.notification.entity.Notification;
import com.awd.monolith.notification.entity.NotificationType;
import com.awd.monolith.notification.repository.NotificationLogRepository;
import com.awd.monolith.notification.repository.NotificationRepository;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Access rules, checked with real RS256 tokens built like those issued by Keycloak.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(NotificationSecurityTest.TestJwtConfig.class)
class NotificationSecurityTest {

    private static final String BASE = "/api/notifications";
    private static final String SEND_BODY = """
            {"userId": 7, "title": "Titre", "message": "Texte", "type": "SYSTEM"}
            """;

    private static final KeyPair KEY_PAIR = generateKeyPair();
    private static final KeyPair OTHER_KEY_PAIR = generateKeyPair();

    @TestConfiguration
    static class TestJwtConfig {
        @Bean
        @Primary
        JwtDecoder testJwtDecoder() {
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

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationLogRepository notificationLogRepository;

    private Long id;

    @BeforeEach
    void setUp() {
        notificationLogRepository.deleteAll();
        notificationRepository.deleteAll();
        id = notificationRepository.save(new Notification(7L, "Titre", "Texte", NotificationType.SYSTEM)).getId();
    }

    private String token(long userId, String role, long validityMs, KeyPair keyPair) {
        try {
            JWTClaimsSet claims = new JWTClaimsSet.Builder()
                    .subject("user@example.com")
                    .claim("id", userId)
                    .claim("role", role)
                    .claim("realm_access", Map.of("roles", List.of(role)))
                    .expirationTime(new Date(System.currentTimeMillis() + validityMs))
                    .build();
            SignedJWT signedJWT = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
            signedJWT.sign(new RSASSASigner((RSAPrivateKey) keyPair.getPrivate()));
            return signedJWT.serialize();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private String token(long userId, String role) {
        return token(userId, role, 60_000, KEY_PAIR);
    }

    private void expect(HttpMethod method, String path, String token, int expectedStatus) throws Exception {
        MockHttpServletRequestBuilder builder = request(method, BASE + path)
                .contentType(MediaType.APPLICATION_JSON).content(SEND_BODY);
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        mockMvc.perform(builder).andExpect(status().is(expectedStatus));
    }

    @Test
    void requestsWithoutAValidTokenGet401() throws Exception {
        for (String token : new String[]{null, "", "abc", token(7, "CLIENT", 60_000, OTHER_KEY_PAIR), token(7, "CLIENT", -65_000, KEY_PAIR)}) {
            expect(HttpMethod.GET, "/user/7", token, 401);
        }
        mockMvc.perform(request(HttpMethod.GET, BASE + "/user/7"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value(BASE + "/user/7"));
    }

    @Test
    void anotherUserGets403Everywhere() throws Exception {
        for (String role : new String[]{"CLIENT", "PROVIDER"}) {
            String other = token(8, role);
            for (String path : new String[]{"", "/user/7", "/user/7/unread", "/user/7/unread-count", "/" + id}) {
                expect(HttpMethod.GET, path, other, 403);
            }
            expect(HttpMethod.PATCH, "/user/7/read-all", other, 403);
            expect(HttpMethod.PATCH, "/" + id + "/read", other, 403);
            expect(HttpMethod.PUT, "/" + id + "/read", other, 403);
            expect(HttpMethod.DELETE, "/" + id, other, 403);
            expect(HttpMethod.POST, "/send", other, 403);
        }
        assertThat(notificationRepository.findById(id)).get()
                .extracting(Notification::getReadAt).isNull();
    }

    @Test
    void ownerCanUseTheirNotificationsButNotTheAdminEndpoints() throws Exception {
        String owner = token(7, "CLIENT");
        for (String path : new String[]{"/user/7", "/user/7/unread", "/user/7/unread-count", "/" + id}) {
            expect(HttpMethod.GET, path, owner, 200);
        }
        expect(HttpMethod.PATCH, "/user/7/read-all", owner, 200);
        expect(HttpMethod.PATCH, "/" + id + "/read", owner, 200);
        expect(HttpMethod.GET, "", owner, 403);
        expect(HttpMethod.POST, "/send", owner, 403);
        expect(HttpMethod.DELETE, "/" + id, owner, 204);
        expect(HttpMethod.GET, "/" + id, owner, 404);
    }

    @Test
    void adminHasAccessToEverything() throws Exception {
        String admin = token(1, "ADMIN");
        expect(HttpMethod.POST, "/send", admin, 202);
        mockMvc.perform(request(HttpMethod.GET, BASE).header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        expect(HttpMethod.GET, "/user/7", admin, 200);
        expect(HttpMethod.DELETE, "/" + id, admin, 204);
    }
}
