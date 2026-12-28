package com.awd.monolith.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.awd.monolith.user.dto.KeycloakTokenResponse;
import com.awd.monolith.user.dto.LoginRequest;
import com.awd.monolith.user.dto.RefreshTokenRequest;
import com.awd.monolith.user.dto.RegisterRequest;
import com.awd.monolith.user.entity.Role;
import com.awd.monolith.user.entity.User;
import com.awd.monolith.user.exception.UnauthorizedException;
import com.awd.monolith.user.repository.UserRepository;
import com.awd.monolith.user.security.RateLimiterFilter;
import com.awd.monolith.user.service.KeycloakClientService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RateLimiterFilter rateLimiterFilter;

    @MockitoBean
    private KeycloakClientService keycloakClientService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    private final Map<String, String> passwordsByEmail = new ConcurrentHashMap<>();
    private final Map<String, Long> userIdByEmail = new ConcurrentHashMap<>();
    private final Map<String, Role> roleByEmail = new ConcurrentHashMap<>();
    private final Map<String, String> emailByKeycloakId = new ConcurrentHashMap<>();
    private final Map<String, String> emailByRefreshToken = new ConcurrentHashMap<>();
    private final Map<String, Jwt> jwtByAccessToken = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        rateLimiterFilter.reset();
        passwordsByEmail.clear();
        userIdByEmail.clear();
        roleByEmail.clear();
        emailByKeycloakId.clear();
        emailByRefreshToken.clear();
        jwtByAccessToken.clear();

        when(keycloakClientService.createUser(anyLong(), anyString(), anyString(), anyString(), anyString(), any(Role.class)))
                .thenAnswer(inv -> {
                    Long userId = inv.getArgument(0);
                    String email = inv.getArgument(1);
                    String password = inv.getArgument(4);
                    Role role = inv.getArgument(5);
                    String kcId = "kc-" + UUID.randomUUID();
                    passwordsByEmail.put(email, password);
                    userIdByEmail.put(email, userId);
                    roleByEmail.put(email, role);
                    emailByKeycloakId.put(kcId, email);
                    return kcId;
                });

        when(keycloakClientService.login(anyString(), anyString())).thenAnswer(inv -> {
            String email = inv.getArgument(0);
            String password = inv.getArgument(1);
            if (!password.equals(passwordsByEmail.get(email))) {
                throw new UnauthorizedException("Invalid email or password");
            }
            return issueMockTokens(email);
        });

        when(keycloakClientService.refresh(anyString())).thenAnswer(inv -> {
            String refreshToken = inv.getArgument(0);
            String email = emailByRefreshToken.remove(refreshToken);
            if (email == null) {
                throw new UnauthorizedException("Invalid or expired refresh token");
            }
            return issueMockTokens(email);
        });

        doAnswer(inv -> {
            String refreshToken = inv.getArgument(0);
            if (emailByRefreshToken.remove(refreshToken) == null) {
                throw new UnauthorizedException("Invalid refresh token");
            }
            return null;
        }).when(keycloakClientService).logout(anyString());

        doAnswer(inv -> {
            String kcId = inv.getArgument(0);
            String email = emailByKeycloakId.get(kcId);
            if (email != null) {
                emailByRefreshToken.entrySet().removeIf(entry -> email.equals(entry.getValue()));
            }
            return null;
        }).when(keycloakClientService).logoutAll(anyString());

        when(jwtDecoder.decode(anyString())).thenAnswer(inv -> {
            String token = inv.getArgument(0);
            Jwt jwt = jwtByAccessToken.get(token);
            if (jwt == null) {
                throw new JwtException("Invalid token");
            }
            return jwt;
        });
    }

    private KeycloakTokenResponse issueMockTokens(String email) {
        String access = "kc-access-" + UUID.randomUUID();
        String refresh = "kc-refresh-" + UUID.randomUUID();
        Long userId = userIdByEmail.get(email);
        Role role = roleByEmail.get(email);

        Jwt jwt = Jwt.withTokenValue(access)
                .header("alg", "RS256")
                .subject(email)
                .claim("id", userId)
                .claim("email", email)
                .claim("role", role.name())
                .claim("realm_access", Map.of("roles", Set.of(role.name())))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900))
                .build();

        jwtByAccessToken.put(access, jwt);
        emailByRefreshToken.put(refresh, email);
        return new KeycloakTokenResponse(access, refresh, 900L);
    }

    @Test
    void registerLoginRefreshLogoutAndLogoutAllFlow() throws Exception {
        RegisterRequest register = new RegisterRequest(
                "John",
                "Doe",
                "john.doe@example.com",
                "StrongPass123!",
                Role.CLIENT,
                "https://cdn.example.com/avatar.png"
        );

        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(register)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value("john.doe@example.com"))
                .andExpect(jsonPath("$.user.role").value("CLIENT"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn();

        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String firstRefresh = regJson.get("refreshToken").asText();

        User savedUser = userRepository.findByEmail("john.doe@example.com").orElseThrow();
        assertThat(savedUser.getKeycloakId()).isNotBlank();
        assertThat(savedUser.getPasswordHash()).isEqualTo("KEYCLOAK_MANAGED");

        // Login
        LoginRequest login = new LoginRequest("john.doe@example.com", "StrongPass123!");
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn();

        JsonNode loginJson = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String accessToken = loginJson.get("accessToken").asText();
        String secondRefresh = loginJson.get("refreshToken").asText();

        // Rotate refresh token
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(secondRefresh))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn();

        String rotatedRefresh = objectMapper.readTree(refreshResult.getResponse().getContentAsString())
                .get("refreshToken").asText();
        assertThat(rotatedRefresh).isNotEqualTo(secondRefresh);

        // Reusing old refresh token fails with 401
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(secondRefresh))))
                .andExpect(status().isUnauthorized());

        // Logout revokes rotatedRefresh
        mockMvc.perform(post("/api/v1/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(rotatedRefresh))))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(rotatedRefresh))))
                .andExpect(status().isUnauthorized());

        // Logout-all revokes remaining active tokens (like firstRefresh)
        mockMvc.perform(post("/api/v1/auth/logout-all")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(firstRefresh))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerDuplicateEmailReturns409AndAdminSelfRegisterReturns403() throws Exception {
        RegisterRequest first = new RegisterRequest("Jane", "Doe", "jane@example.com", "StrongPass123!", null, null);
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(first)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(first)))
                .andExpect(status().isConflict());

        RegisterRequest adminAttempt = new RegisterRequest("Boss", "Admin", "boss@example.com", "StrongPass123!", Role.ADMIN, null);
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(adminAttempt)))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginWithWrongPasswordReturns401AndInvalidInputReturns400() throws Exception {
        RegisterRequest register = new RegisterRequest("Bob", "Lee", "bob@example.com", "StrongPass123!", null, null);
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(register)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("bob@example.com", "WrongPass!"))))
                .andExpect(status().isUnauthorized());

        RegisterRequest invalid = new RegisterRequest("", "", "not-an-email", "123", null, null);
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.email").exists())
                .andExpect(jsonPath("$.validationErrors.password").exists());
    }
}
