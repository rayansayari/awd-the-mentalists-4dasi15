package com.awd.monolith.user.service;

import com.awd.monolith.user.dto.PublicProfileResponse;
import com.awd.monolith.user.dto.UpdatePasswordRequest;
import com.awd.monolith.user.dto.UpdateUserRequest;
import com.awd.monolith.user.dto.UserResponse;
import com.awd.monolith.user.entity.Role;
import com.awd.monolith.user.entity.User;
import com.awd.monolith.user.event.UserEventMessage;
import com.awd.monolith.user.event.UserEventType;
import com.awd.monolith.user.exception.ConflictException;
import com.awd.monolith.user.exception.ResourceNotFoundException;
import com.awd.monolith.user.repository.UserRepository;
import java.util.Collection;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service managing user CRUD, role changes, password updates, Keycloak synchronization,
 * and domain event hooks.
 */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final UserRepository userRepository;
    private final KeycloakClientService keycloakClientService;
    private final ApplicationEventPublisher eventPublisher;

    public UserService(
            UserRepository userRepository,
            KeycloakClientService keycloakClientService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.userRepository = userRepository;
        this.keycloakClientService = keycloakClientService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return UserResponse.from(getUserOrThrow(id));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return userRepository.findAll().stream()
                .map(UserResponse::from)
                .toList();
    }

    /**
     * Public identity of the given professionals. Ids of clients and admins are ignored.
     */
    @Transactional(readOnly = true)
    public List<PublicProfileResponse> findPublicProfiles(Collection<Long> ids) {
        return userRepository.findByIdInAndRole(ids, Role.PROVIDER).stream()
                .map(PublicProfileResponse::from)
                .toList();
    }

    @Transactional
    public UserResponse update(Long id, UpdateUserRequest dto) {
        User user = getUserOrThrow(id);

        if (dto.name() != null && !dto.name().isBlank()) {
            user.setName(dto.name().trim());
        }
        if (dto.lastname() != null && !dto.lastname().isBlank()) {
            user.setLastname(dto.lastname().trim());
        }
        if (dto.email() != null && !dto.email().isBlank()) {
            String normalizedEmail = dto.email().trim().toLowerCase();
            if (!normalizedEmail.equals(user.getEmail()) && userRepository.existsByEmail(normalizedEmail)) {
                throw new ConflictException("Email is already in use");
            }
            user.setEmail(normalizedEmail);
        }
        if (dto.imageUrl() != null) {
            user.setImageUrl(dto.imageUrl());
        }

        User saved = userRepository.save(user);
        keycloakClientService.updateUser(
                saved.getKeycloakId(),
                saved.getId(),
                saved.getEmail(),
                saved.getName(),
                saved.getLastname(),
                saved.getRole()
        );
        publishEvent(UserEventType.USER_UPDATED, saved);
        return UserResponse.from(saved);
    }

    @Transactional
    public void updatePassword(Long id, UpdatePasswordRequest dto) {
        User user = getUserOrThrow(id);
        keycloakClientService.verifyCurrentPassword(user.getEmail(), dto.currentPassword());
        keycloakClientService.updatePassword(user.getKeycloakId(), dto.newPassword());
        log.info("Password updated in Keycloak for userId={}", user.getId());
    }

    @Transactional
    public UserResponse changeRole(Long id, Role role) {
        User user = getUserOrThrow(id);
        Role previousRole = user.getRole();
        user.setRole(role);
        User saved = userRepository.save(user);
        keycloakClientService.changeRole(
                saved.getKeycloakId(),
                saved.getId(),
                saved.getEmail(),
                saved.getName(),
                saved.getLastname(),
                previousRole,
                role
        );
        publishEvent(UserEventType.USER_UPDATED, saved);
        return UserResponse.from(saved);
    }

    @Transactional
    public void delete(Long id) {
        User user = getUserOrThrow(id);
        keycloakClientService.deleteUser(user.getKeycloakId());
        userRepository.delete(user);
        publishEvent(UserEventType.USER_DELETED, user);
    }

    private User getUserOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    private void publishEvent(UserEventType eventType, User user) {
        UserEventMessage event = UserEventMessage.of(eventType, user);
        log.info("Domain event queued for RabbitMQ: eventId={}, type={}, userId={}, role={}",
                event.eventId(), event.eventType(), event.userId(), event.role());
        eventPublisher.publishEvent(event);
    }
}
