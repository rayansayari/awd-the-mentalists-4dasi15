package com.awd.monolith.user.config;

import com.awd.monolith.user.entity.Role;
import com.awd.monolith.user.entity.User;
import com.awd.monolith.user.repository.UserRepository;
import com.awd.monolith.user.service.KeycloakClientService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Seeds a default ADMIN account in both MySQL and Keycloak so the platform has an initial administrator.
 */
@Component
@ConditionalOnProperty(name = "app.admin.bootstrap-enabled", havingValue = "true", matchIfMissing = true)
public class AdminUserInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminUserInitializer.class);

    private final UserRepository userRepository;
    private final KeycloakClientService keycloakClientService;
    private final String adminEmail;
    private final String adminPassword;
    private final String adminName;
    private final String adminLastname;

    public AdminUserInitializer(
            UserRepository userRepository,
            KeycloakClientService keycloakClientService,
            @Value("${app.admin.email:admin@servicehub.local}") String adminEmail,
            @Value("${app.admin.password:Admin@12345}") String adminPassword,
            @Value("${app.admin.name:Admin}") String adminName,
            @Value("${app.admin.lastname:ServiceHub}") String adminLastname
    ) {
        this.userRepository = userRepository;
        this.keycloakClientService = keycloakClientService;
        this.adminEmail = adminEmail.trim().toLowerCase();
        this.adminPassword = adminPassword;
        this.adminName = adminName;
        this.adminLastname = adminLastname;
    }

    @Override
    public void run(ApplicationArguments args) {
        User admin = userRepository.findByEmail(adminEmail).orElseGet(() -> {
            User created = new User(adminName, adminLastname, adminEmail, null, Role.ADMIN, null);
            return userRepository.save(created);
        });

        try {
            String keycloakId = keycloakClientService.ensureUserExists(
                    admin.getId(),
                    admin.getEmail(),
                    admin.getName(),
                    admin.getLastname(),
                    adminPassword,
                    Role.ADMIN
            );
            if (!keycloakId.equals(admin.getKeycloakId())) {
                admin.setKeycloakId(keycloakId);
                userRepository.save(admin);
            }
            log.info("Default ADMIN account synchronized: email={}, userId={}, keycloakId={}",
                    admin.getEmail(), admin.getId(), keycloakId);
        } catch (Exception ex) {
            log.warn("Could not synchronize default ADMIN user with Keycloak at startup: {}", ex.getMessage());
        }
    }
}
