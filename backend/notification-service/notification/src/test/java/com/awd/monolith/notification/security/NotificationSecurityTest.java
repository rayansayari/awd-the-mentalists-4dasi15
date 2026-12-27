package com.awd.monolith.notification.security;

import com.awd.monolith.notification.entity.Notification;
import com.awd.monolith.notification.entity.NotificationType;
import com.awd.monolith.notification.repository.NotificationLogRepository;
import com.awd.monolith.notification.repository.NotificationRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Access rules, checked with real tokens built like those of the User Service.
 */
@SpringBootTest
@AutoConfigureMockMvc
class NotificationSecurityTest {

    private static final String BASE = "/api/notifications";
    private static final String SEND_BODY = """
            {"userId": 7, "title": "Titre", "message": "Texte", "type": "SYSTEM"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationLogRepository notificationLogRepository;

    @Value("${jwt.secret}")
    private String secret;

    private Long id;

    @BeforeEach
    void setUp() {
        notificationLogRepository.deleteAll();
        notificationRepository.deleteAll();
        id = notificationRepository.save(new Notification(7L, "Titre", "Texte", NotificationType.SYSTEM)).getId();
    }

    private String token(long userId, String role, long validityMs, SecretKey key) {
        return Jwts.builder().subject("user@example.com")
                .claims(Map.of("id", userId, "role", role))
                .expiration(new Date(System.currentTimeMillis() + validityMs))
                .signWith(key).compact();
    }

    private String token(long userId, String role) {
        return token(userId, role, 60_000, Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret)));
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
        SecretKey otherKey = Jwts.SIG.HS256.key().build();
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        for (String token : new String[]{null, "", "abc", token(7, "CLIENT", 60_000, otherKey), token(7, "CLIENT", -1_000, key)}) {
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
