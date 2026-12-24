package com.reserv.catalogue.controller;

import com.reserv.catalogue.client.ProviderClient;
import com.reserv.catalogue.client.UserClient;
import com.reserv.catalogue.client.dto.ProviderPublicProfileDto;
import com.reserv.catalogue.client.dto.ProviderSkillDto;
import com.reserv.catalogue.client.dto.ServiceWithProviderResponse;
import com.reserv.catalogue.client.dto.UserDto;
import com.reserv.catalogue.dto.ServiceResponse;
import com.reserv.catalogue.service.CatalogueService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controleur exposant les appels synchrones OpenFeign du Service Catalogue
 * vers user-service et provider-service (decouverts via Eureka en profil integration).
 */
@RestController
@RequestMapping("/api/services")
@RequiredArgsConstructor
public class CatalogueSyncController {

    private final CatalogueService catalogueService;
    private final UserClient userClient;
    private final ProviderClient providerClient;

    @GetMapping("/sync/user/me")
    public ResponseEntity<UserDto> getCurrentUser() {
        return ResponseEntity.ok(userClient.getCurrentUser());
    }

    @GetMapping("/sync/user/{id}")
    public ResponseEntity<UserDto> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(userClient.getUserById(id));
    }

    @GetMapping("/sync/provider/{id}")
    public ResponseEntity<ProviderPublicProfileDto> getProviderPublicProfile(@PathVariable Long id) {
        return ResponseEntity.ok(providerClient.getPublicProfile(id));
    }

    @GetMapping("/sync/provider/skills")
    public ResponseEntity<List<ProviderSkillDto>> getProviderSkills() {
        return ResponseEntity.ok(providerClient.getAllSkills());
    }

    /**
     * Endpoint enrichi : recupere la prestation depuis la BD locale catalogue_db
     * et complete avec le profil public du prestataire via OpenFeign.
     */
    @GetMapping("/{id}/with-provider/{providerId}")
    public ResponseEntity<ServiceWithProviderResponse> getServiceWithProvider(
            @PathVariable Long id,
            @PathVariable Long providerId
    ) {
        ServiceResponse service = catalogueService.getServiceById(id);
        ProviderPublicProfileDto provider = providerClient.getPublicProfile(providerId);
        return ResponseEntity.ok(new ServiceWithProviderResponse(service, provider));
    }
}
