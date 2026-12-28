package com.awd.monolith.user.service;

import com.awd.monolith.user.config.KeycloakProperties;
import com.awd.monolith.user.dto.KeycloakTokenResponse;
import com.awd.monolith.user.entity.Role;
import com.awd.monolith.user.exception.ConflictException;
import com.awd.monolith.user.exception.UnauthorizedException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/**
 * Client for Keycloak OpenID Connect token endpoints and Admin REST API.
 * User registration, login, refresh, logout, and profile mutations stay in user-service
 * while Keycloak owns credential verification and RS256 JWT issuance/revocation.
 */
@Service
public class KeycloakClientService {

    private static final Logger log = LoggerFactory.getLogger(KeycloakClientService.class);
    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
            new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST_OF_MAP_TYPE =
            new ParameterizedTypeReference<>() {};

    private final KeycloakProperties properties;
    private final RestClient restClient;

    public KeycloakClientService(KeycloakProperties properties) {
        this.properties = properties;
        this.restClient = RestClient.create();
    }

    public KeycloakTokenResponse login(String email, String password) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", properties.getClientId());
        form.add("client_secret", properties.getClientSecret());
        form.add("username", email);
        form.add("password", password);

        try {
            Map<String, Object> body = restClient.post()
                    .uri(properties.tokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(MAP_TYPE);
            return toTokenResponse(body);
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.UNAUTHORIZED || ex.getStatusCode() == HttpStatus.BAD_REQUEST) {
                throw new UnauthorizedException("Invalid email or password");
            }
            throw ex;
        }
    }

    public KeycloakTokenResponse refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new UnauthorizedException("Refresh token must not be blank");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "refresh_token");
        form.add("client_id", properties.getClientId());
        form.add("client_secret", properties.getClientSecret());
        form.add("refresh_token", refreshToken);

        try {
            Map<String, Object> body = restClient.post()
                    .uri(properties.tokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(MAP_TYPE);
            return toTokenResponse(body);
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.UNAUTHORIZED || ex.getStatusCode() == HttpStatus.BAD_REQUEST) {
                throw new UnauthorizedException("Invalid or expired refresh token");
            }
            throw ex;
        }
    }

    public void logout(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new UnauthorizedException("Refresh token must not be blank");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", properties.getClientId());
        form.add("client_secret", properties.getClientSecret());
        form.add("refresh_token", refreshToken);

        try {
            restClient.post()
                    .uri(properties.logoutUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException ex) {
            if (ex.getStatusCode() == HttpStatus.UNAUTHORIZED || ex.getStatusCode() == HttpStatus.BAD_REQUEST) {
                throw new UnauthorizedException("Invalid refresh token");
            }
            throw ex;
        }
    }

    public void verifyCurrentPassword(String email, String currentPassword) {
        KeycloakTokenResponse tokens = login(email, currentPassword);
        if (tokens.refreshToken() != null && !tokens.refreshToken().isBlank()) {
            try {
                logout(tokens.refreshToken());
            } catch (Exception ex) {
                log.debug("Failed to revoke temporary verification session for {}: {}", email, ex.getMessage());
            }
        }
    }

    public String createUser(
            Long userId,
            String email,
            String firstName,
            String lastName,
            String rawPassword,
            Role role
    ) {
        String adminToken = getServiceAccountToken();
        Map<String, Object> payload = buildUserPayload(userId, email, firstName, lastName, role);
        payload.put("credentials", List.of(Map.of(
                "type", "password",
                "value", rawPassword,
                "temporary", false
        )));

        ResponseEntity<Void> response;
        try {
            response = restClient.post()
                    .uri(properties.adminUsersUri())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.Conflict ex) {
            throw new ConflictException("Email is already registered in Keycloak");
        }

        String keycloakId = extractUserIdFromLocation(response.getHeaders().getLocation())
                .or(() -> findUserIdByEmail(adminToken, email))
                .orElseThrow(() -> new IllegalStateException("Keycloak did not return created user id for " + email));

        assignRealmRole(adminToken, keycloakId, role);
        return keycloakId;
    }

    public String ensureUserExists(
            Long userId,
            String email,
            String firstName,
            String lastName,
            String rawPassword,
            Role role
    ) {
        String adminToken = getServiceAccountToken();
        Optional<String> existingId = findUserIdByEmail(adminToken, email);
        if (existingId.isPresent()) {
            String keycloakId = existingId.get();
            updateUserWithToken(adminToken, keycloakId, userId, email, firstName, lastName, role);
            assignRealmRole(adminToken, keycloakId, role);
            return keycloakId;
        }
        return createUser(userId, email, firstName, lastName, rawPassword, role);
    }

    public void updateUser(
            String keycloakId,
            Long userId,
            String email,
            String firstName,
            String lastName,
            Role role
    ) {
        if (keycloakId == null || keycloakId.isBlank()) {
            return;
        }
        String adminToken = getServiceAccountToken();
        updateUserWithToken(adminToken, keycloakId, userId, email, firstName, lastName, role);
    }

    public void updatePassword(String keycloakId, String newPassword) {
        if (keycloakId == null || keycloakId.isBlank()) {
            return;
        }
        String adminToken = getServiceAccountToken();
        Map<String, Object> credential = Map.of(
                "type", "password",
                "value", newPassword,
                "temporary", false
        );
        restClient.put()
                .uri(properties.adminUsersUri() + "/{id}/reset-password", keycloakId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(credential)
                .retrieve()
                .toBodilessEntity();

        logoutAllWithToken(adminToken, keycloakId);
    }

    public void changeRole(
            String keycloakId,
            Long userId,
            String email,
            String firstName,
            String lastName,
            Role oldRole,
            Role newRole
    ) {
        if (keycloakId == null || keycloakId.isBlank()) {
            return;
        }
        String adminToken = getServiceAccountToken();
        updateUserWithToken(adminToken, keycloakId, userId, email, firstName, lastName, newRole);
        if (oldRole != null && oldRole != newRole) {
            removeRealmRole(adminToken, keycloakId, oldRole);
        }
        assignRealmRole(adminToken, keycloakId, newRole);
    }

    public void logoutAll(String keycloakId) {
        if (keycloakId == null || keycloakId.isBlank()) {
            return;
        }
        String adminToken = getServiceAccountToken();
        logoutAllWithToken(adminToken, keycloakId);
    }

    public boolean isTokenActive(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            return false;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", properties.getClientId());
        form.add("client_secret", properties.getClientSecret());
        form.add("token", accessToken);

        try {
            Map<String, Object> body = restClient.post()
                    .uri(properties.introspectionUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(MAP_TYPE);
            return body != null && Boolean.TRUE.equals(body.get("active"));
        } catch (Exception ex) {
            log.warn("Keycloak token introspection failed: {}", ex.getMessage());
            return false;
        }
    }

    public void deleteUser(String keycloakId) {
        if (keycloakId == null || keycloakId.isBlank()) {
            return;
        }
        String adminToken = getServiceAccountToken();
        try {
            restClient.delete()
                    .uri(properties.adminUsersUri() + "/{id}", keycloakId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ex) {
            log.debug("Keycloak user {} already deleted", keycloakId);
        }
    }

    private void updateUserWithToken(
            String adminToken,
            String keycloakId,
            Long userId,
            String email,
            String firstName,
            String lastName,
            Role role
    ) {
        Map<String, Object> payload = buildUserPayload(userId, email, firstName, lastName, role);
        restClient.put()
                .uri(properties.adminUsersUri() + "/{id}", keycloakId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toBodilessEntity();
    }

    private void logoutAllWithToken(String adminToken, String keycloakId) {
        restClient.post()
                .uri(properties.adminUsersUri() + "/{id}/logout", keycloakId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .retrieve()
                .toBodilessEntity();
    }

    private void assignRealmRole(String adminToken, String keycloakId, Role role) {
        Map<String, Object> roleRep = fetchRealmRole(adminToken, role);
        restClient.post()
                .uri(properties.adminUsersUri() + "/{id}/role-mappings/realm", keycloakId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(List.of(roleRep))
                .retrieve()
                .toBodilessEntity();
    }

    private void removeRealmRole(String adminToken, String keycloakId, Role role) {
        try {
            Map<String, Object> roleRep = fetchRealmRole(adminToken, role);
            restClient.method(HttpMethod.DELETE)
                    .uri(properties.adminUsersUri() + "/{id}/role-mappings/realm", keycloakId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(List.of(roleRep))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException.NotFound ex) {
            log.debug("Role {} not found when removing from Keycloak user {}", role, keycloakId);
        }
    }

    private Map<String, Object> fetchRealmRole(String adminToken, Role role) {
        Map<String, Object> roleRep = restClient.get()
                .uri(properties.adminRolesUri() + "/{roleName}", role.name())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .retrieve()
                .body(MAP_TYPE);
        if (roleRep == null || !roleRep.containsKey("id")) {
            throw new IllegalStateException("Keycloak realm role not found: " + role.name());
        }
        return Map.of("id", roleRep.get("id"), "name", roleRep.get("name"));
    }

    private Optional<String> findUserIdByEmail(String adminToken, String email) {
        List<Map<String, Object>> users = restClient.get()
                .uri(properties.adminUsersUri() + "?email={email}&exact=true", email)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .retrieve()
                .body(LIST_OF_MAP_TYPE);
        if (users == null || users.isEmpty()) {
            return Optional.empty();
        }
        Object id = users.get(0).get("id");
        return id != null ? Optional.of(String.valueOf(id)) : Optional.empty();
    }

    private String getServiceAccountToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", properties.getClientId());
        form.add("client_secret", properties.getClientSecret());

        Map<String, Object> body = restClient.post()
                .uri(properties.tokenUri())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(MAP_TYPE);
        if (body == null || body.get("access_token") == null) {
            throw new IllegalStateException("Failed to acquire Keycloak service account access token");
        }
        return String.valueOf(body.get("access_token"));
    }

    private Map<String, Object> buildUserPayload(
            Long userId,
            String email,
            String firstName,
            String lastName,
            Role role
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("username", email);
        payload.put("email", email);
        payload.put("firstName", firstName);
        payload.put("lastName", lastName);
        payload.put("enabled", true);
        payload.put("emailVerified", true);
        payload.put("attributes", Map.of(
                "user_id", List.of(String.valueOf(userId)),
                "app_role", List.of(role.name())
        ));
        return payload;
    }

    private Optional<String> extractUserIdFromLocation(URI location) {
        if (location == null || location.getPath() == null) {
            return Optional.empty();
        }
        String path = location.getPath();
        int lastSlash = path.lastIndexOf('/');
        if (lastSlash < 0 || lastSlash == path.length() - 1) {
            return Optional.empty();
        }
        return Optional.of(path.substring(lastSlash + 1));
    }

    private KeycloakTokenResponse toTokenResponse(Map<String, Object> body) {
        if (body == null || body.get("access_token") == null) {
            throw new UnauthorizedException("Failed to obtain access token from Keycloak");
        }
        String accessToken = String.valueOf(body.get("access_token"));
        String refreshToken = body.get("refresh_token") != null ? String.valueOf(body.get("refresh_token")) : null;
        long expiresIn = body.get("expires_in") instanceof Number number ? number.longValue() : 900L;
        return new KeycloakTokenResponse(accessToken, refreshToken, expiresIn);
    }
}
