package com.awd.monolith.user.controller;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.awd.monolith.user.dto.ChangeRoleRequest;
import com.awd.monolith.user.dto.KeycloakTokenResponse;
import com.awd.monolith.user.dto.LoginRequest;
import com.awd.monolith.user.dto.UpdatePasswordRequest;
import com.awd.monolith.user.dto.UpdateUserRequest;
import com.awd.monolith.user.entity.Role;
import com.awd.monolith.user.entity.User;
import com.awd.monolith.user.exception.UnauthorizedException;
import com.awd.monolith.user.repository.UserRepository;
import com.awd.monolith.user.security.RateLimiterFilter;
import com.awd.monolith.user.service.KeycloakClientService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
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

@SpringBootTest
@AutoConfigureMockMvc
class UserControllerIntegrationTest {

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

    private User clientUser;
    private User otherUser;
    private User adminUser;
    private String clientToken;
    private String adminToken;

    private final Map<String, String> passwordsByEmail = new ConcurrentHashMap<>();
    private final Map<String, Jwt> tokens = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
        rateLimiterFilter.reset();
        passwordsByEmail.clear();
        tokens.clear();

        clientUser = saveUser("Client", "One", "client1@example.com", Role.CLIENT, "kc-client-1");
        otherUser = saveUser("Client", "Two", "client2@example.com", Role.CLIENT, "kc-client-2");
        adminUser = saveUser("Super", "Admin", "admin@example.com", Role.ADMIN, "kc-admin-1");

        clientToken = registerJwt("client-token", clientUser);
        adminToken = registerJwt("admin-token", adminUser);

        when(jwtDecoder.decode(anyString())).thenAnswer(inv -> {
            Jwt jwt = tokens.get(inv.getArgument(0));
            if (jwt == null) {
                throw new JwtException("Invalid token");
            }
            return jwt;
        });

        doAnswer(inv -> {
            String email = inv.getArgument(0);
            String current = inv.getArgument(1);
            if (!current.equals(passwordsByEmail.get(email))) {
                throw new UnauthorizedException("Current password is incorrect");
            }
            return null;
        }).when(keycloakClientService).verifyCurrentPassword(anyString(), anyString());

        doAnswer(inv -> {
            String kcId = inv.getArgument(0);
            String newPassword = inv.getArgument(1);
            if (kcId.equals(clientUser.getKeycloakId())) {
                passwordsByEmail.put(clientUser.getEmail(), newPassword);
            }
            return null;
        }).when(keycloakClientService).updatePassword(anyString(), anyString());

        when(keycloakClientService.login(anyString(), anyString())).thenAnswer(inv -> {
            String email = inv.getArgument(0);
            String password = inv.getArgument(1);
            if (!password.equals(passwordsByEmail.get(email))) {
                throw new UnauthorizedException("Invalid email or password");
            }
            return new KeycloakTokenResponse(clientToken, "refresh-token", 900L);
        });
    }

    private User saveUser(String name, String last, String email, Role role, String kcId) {
        User user = new User(name, last, email, null, role, null);
        user.setKeycloakId(kcId);
        passwordsByEmail.put(email, "Password123!");
        return userRepository.save(user);
    }

    private String registerJwt(String tokenValue, User user) {
        Jwt jwt = Jwt.withTokenValue(tokenValue)
                .header("alg", "RS256")
                .subject(user.getEmail())
                .claim("id", user.getId())
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .claim("realm_access", Map.of("roles", Set.of(user.getRole().name())))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(900))
                .build();
        tokens.put(tokenValue, jwt);
        return tokenValue;
    }

    @Test
    void getMeAndUpdateMeWorkForAuthenticatedUser() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/users/me")
                        .header("Authorization", "Bearer " + clientToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("client1@example.com"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        UpdateUserRequest update = new UpdateUserRequest("UpdatedName", "UpdatedLast", null, "https://img.test/a.png");
        mockMvc.perform(put("/api/v1/users/me")
                        .header("Authorization", "Bearer " + clientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("UpdatedName"))
                .andExpect(jsonPath("$.lastname").value("UpdatedLast"))
                .andExpect(jsonPath("$.imageUrl").value("https://img.test/a.png"));
    }

    @Test
    void rbacEnforcedOnGetAllChangeRoleAndDelete() throws Exception {
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + clientToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/users/{id}/role", otherUser.getId())
                        .header("Authorization", "Bearer " + clientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangeRoleRequest(Role.PROVIDER))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/users/{id}", otherUser.getId())
                        .header("Authorization", "Bearer " + clientToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        mockMvc.perform(patch("/api/v1/users/{id}/role", otherUser.getId())
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChangeRoleRequest(Role.PROVIDER))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("PROVIDER"));

        mockMvc.perform(delete("/api/v1/users/{id}", otherUser.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        verify(keycloakClientService).deleteUser(otherUser.getKeycloakId());

        mockMvc.perform(get("/api/v1/users/{id}", otherUser.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void ownershipAndPasswordUpdateEnforced() throws Exception {
        mockMvc.perform(get("/api/v1/users/{id}", otherUser.getId())
                        .header("Authorization", "Bearer " + clientToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/users/{id}", otherUser.getId())
                        .header("Authorization", "Bearer " + clientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateUserRequest("Hack", null, null, null))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/users/{id}", clientUser.getId())
                        .header("Authorization", "Bearer " + clientToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(clientUser.getId()));

        mockMvc.perform(put("/api/v1/users/{id}/password", clientUser.getId())
                        .header("Authorization", "Bearer " + clientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdatePasswordRequest("WrongPass!", "NewStrongPass1!"))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/v1/users/{id}/password", clientUser.getId())
                        .header("Authorization", "Bearer " + clientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdatePasswordRequest("Password123!", "NewStrongPass1!"))))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("client1@example.com", "NewStrongPass1!"))))
                .andExpect(status().isOk());
    }

    @Test
    void publicProfilesExposeOnlyTheNameOfProviders() throws Exception {
        User provider = saveUser("Sami", "Trabelsi", "sami@example.com", Role.PROVIDER, "kc-provider-1");
        String ids = provider.getId() + "," + otherUser.getId() + "," + adminUser.getId() + ",999999";

        mockMvc.perform(get("/api/v1/users/public-profiles").param("ids", ids))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/users/public-profiles").param("ids", ids)
                        .header("Authorization", "Bearer " + clientToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].length()").value(3))
                .andExpect(jsonPath("$[0].id").value(provider.getId()))
                .andExpect(jsonPath("$[0].name").value("Sami"))
                .andExpect(jsonPath("$[0].lastname").value("Trabelsi"));

        mockMvc.perform(get("/api/v1/users/{id}", provider.getId())
                        .header("Authorization", "Bearer " + clientToken))
                .andExpect(status().isForbidden());
    }
}
