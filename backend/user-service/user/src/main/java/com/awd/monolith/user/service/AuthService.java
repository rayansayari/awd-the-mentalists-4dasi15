package com.awd.monolith.user.service;

import com.awd.monolith.user.dto.AuthResponse;
import com.awd.monolith.user.dto.KeycloakTokenResponse;
import com.awd.monolith.user.dto.LoginRequest;
import com.awd.monolith.user.dto.RegisterRequest;
import com.awd.monolith.user.dto.UserResponse;
import com.awd.monolith.user.entity.Role;
import com.awd.monolith.user.entity.User;
import com.awd.monolith.user.event.UserEventMessage;
import com.awd.monolith.user.event.UserEventType;
import com.awd.monolith.user.exception.ConflictException;
import com.awd.monolith.user.exception.ForbiddenException;
import com.awd.monolith.user.exception.ResourceNotFoundException;
import com.awd.monolith.user.exception.UnauthorizedException;
import com.awd.monolith.user.repository.UserRepository;
import com.awd.monolith.user.security.KeycloakJwtAuthenticationConverter;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles user registration, authentication, and token lifecycle while delegating
 * credential verification and RS256 token issuance/revocation to Keycloak.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final KeycloakClientService keycloakClientService;
    private final JwtDecoder jwtDecoder;
    private final KeycloakJwtAuthenticationConverter jwtConverter;
    private final ApplicationEventPublisher eventPublisher;

    public AuthService(
            UserRepository userRepository,
            KeycloakClientService keycloakClientService,
            JwtDecoder jwtDecoder,
            KeycloakJwtAuthenticationConverter jwtConverter,
            ApplicationEventPublisher eventPublisher
    ) {
        this.userRepository = userRepository;
        this.keycloakClientService = keycloakClientService;
        this.jwtDecoder = jwtDecoder;
        this.jwtConverter = jwtConverter;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public AuthResponse register(RegisterRequest dto) {
        String normalizedEmail = dto.email().trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("Email is already registered");
        }

        Role targetRole = dto.role() == null ? Role.CLIENT : dto.role();
        if (targetRole == Role.ADMIN) {
            throw new ForbiddenException("Cannot self-register with ADMIN role");
        }

        User user = new User(
                dto.name().trim(),
                dto.lastname().trim(),
                normalizedEmail,
                null,
                targetRole,
                dto.imageUrl()
        );
        User savedUser = userRepository.saveAndFlush(user);

        String keycloakId = keycloakClientService.createUser(
                savedUser.getId(),
                savedUser.getEmail(),
                savedUser.getName(),
                savedUser.getLastname(),
                dto.password(),
                targetRole
        );

        try {
            savedUser.setKeycloakId(keycloakId);
            savedUser = userRepository.save(savedUser);
            KeycloakTokenResponse tokens = keycloakClientService.login(savedUser.getEmail(), dto.password());
            eventPublisher.publishEvent(UserEventMessage.of(UserEventType.USER_CREATED, savedUser));
            return toAuthResponse(tokens, savedUser);
        } catch (RuntimeException ex) {
            keycloakClientService.deleteUser(keycloakId);
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest dto) {
        String normalizedEmail = dto.email().trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        KeycloakTokenResponse tokens = keycloakClientService.login(normalizedEmail, dto.password());
        return toAuthResponse(tokens, user);
    }

    @Transactional(readOnly = true)
    public AuthResponse rotateRefresh(String rawToken) {
        KeycloakTokenResponse tokens = keycloakClientService.refresh(rawToken);
        User user = resolveUserFromAccessToken(tokens.accessToken());
        return toAuthResponse(tokens, user);
    }

    public void logout(String rawToken) {
        keycloakClientService.logout(rawToken);
    }

    @Transactional(readOnly = true)
    public void logoutAll(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        keycloakClientService.logoutAll(user.getKeycloakId());
    }

    private User resolveUserFromAccessToken(String accessToken) {
        try {
            Jwt jwt = jwtDecoder.decode(accessToken);
            Long userId = jwtConverter.extractUserId(jwt);
            return userRepository.findById(userId)
                    .orElseThrow(() -> new UnauthorizedException("User no longer exists"));
        } catch (JwtException | IllegalArgumentException ex) {
            throw new UnauthorizedException("Invalid access token returned by Keycloak");
        }
    }

    private AuthResponse toAuthResponse(KeycloakTokenResponse tokens, User user) {
        return AuthResponse.of(
                tokens.accessToken(),
                tokens.refreshToken(),
                tokens.expiresIn(),
                UserResponse.from(user)
        );
    }
}
