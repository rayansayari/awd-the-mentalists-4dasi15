package com.awd.provider.controller;

import com.awd.provider.dto.ProviderBookingInfoResponse;
import com.awd.provider.dto.ProviderCreateRequest;
import com.awd.provider.dto.ProviderEligibilityResponse;
import com.awd.provider.dto.ProviderExistenceResponse;
import com.awd.provider.dto.ProviderPublicProfileResponse;
import com.awd.provider.dto.ProviderResponse;
import com.awd.provider.dto.ProviderUpdateRequest;
import com.awd.provider.service.ProviderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

/**
 * Controleur REST des profils prestataires (/api/providers).
 * La creation passe par POST (/api/providers ou /api/providers/by-user/{userId}),
 * tandis que GET /by-user/{userId} reste strictement en lecture seule.
 */
@RestController
@RequestMapping("/api/providers")
@RequiredArgsConstructor
public class ProviderController {

    private final ProviderService providerService;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or (hasRole('PROVIDER') and @providerSecurity.isSameUser(#request.userId(), authentication))")
    public ResponseEntity<ProviderResponse> create(@Valid @RequestBody ProviderCreateRequest request) {
        ProviderResponse created = providerService.createProvider(request);
        return ResponseEntity.created(URI.create("/api/providers/" + created.id())).body(created);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<ProviderResponse> getAll() {
        return providerService.getAll();
    }

    /** Annuaire des prestataires actifs, pour tout utilisateur connecte. */
    @GetMapping("/public")
    public List<ProviderPublicProfileResponse> getPublicProviders() {
        return providerService.getPublicProviders();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or (hasRole('PROVIDER') and @providerSecurity.isOwner(#id, authentication))")
    public ProviderResponse getById(@PathVariable Long id) {
        return providerService.getProfile(id);
    }

    /** Vue dediee au Booking Service (statut, competences, zones, disponibilites). */
    @GetMapping("/{id}/booking-info")
    public ProviderBookingInfoResponse getBookingInfo(@PathVariable Long id) {
        return providerService.getBookingInfo(id);
    }

    /** Verification d'existence et de statut d'un prestataire. */
    @GetMapping("/{id}/exists")
    public ProviderExistenceResponse checkExists(@PathVariable Long id) {
        return providerService.checkExists(id);
    }

    /** Verification d'eligibilite (statut ACTIVE, competence et ville optionnelles). */
    @GetMapping("/{id}/eligibility")
    public ProviderEligibilityResponse checkEligibility(
            @PathVariable Long id,
            @RequestParam(required = false) Long skillId,
            @RequestParam(required = false) String city) {
        return providerService.checkEligibility(id, skillId, city);
    }

    /** Profil public sans donnees sensibles (destine notamment au Review Service). */
    @GetMapping("/{id}/public-profile")
    public ProviderPublicProfileResponse getPublicProfile(@PathVariable Long id) {
        return providerService.getPublicProfile(id);
    }

    /** Recupere le profil prestataire existant lie a un utilisateur (404 si absent). */
    @GetMapping("/by-user/{userId}")
    @PreAuthorize("hasRole('ADMIN') or (hasRole('PROVIDER') and @providerSecurity.isSameUser(#userId, authentication))")
    public ProviderResponse getByUserId(@PathVariable Long userId) {
        return providerService.getByUserId(userId);
    }

    /** Initialise le profil prestataire lie a un utilisateur PROVIDER (201 si cree, 200 si deja present). */
    @PostMapping("/by-user/{userId}")
    @PreAuthorize("hasRole('ADMIN') or (hasRole('PROVIDER') and @providerSecurity.isSameUser(#userId, authentication))")
    public ResponseEntity<ProviderResponse> initByUserId(@PathVariable Long userId) {
        ProviderService.ProviderInitResult result = providerService.initOrGetByUserId(userId);
        if (result.created()) {
            return ResponseEntity.created(URI.create("/api/providers/" + result.response().id()))
                    .body(result.response());
        }
        return ResponseEntity.status(HttpStatus.OK).body(result.response());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or (hasRole('PROVIDER') and @providerSecurity.isOwner(#id, authentication))")
    public ProviderResponse update(@PathVariable Long id, @Valid @RequestBody ProviderUpdateRequest request) {
        return providerService.updateProfile(id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or (hasRole('PROVIDER') and @providerSecurity.isOwner(#id, authentication))")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        providerService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN') or (hasRole('PROVIDER') and @providerSecurity.isOwner(#id, authentication))")
    public ProviderResponse activate(@PathVariable Long id) {
        return providerService.activate(id);
    }

    @PatchMapping("/{id}/suspend")
    @PreAuthorize("hasRole('ADMIN') or (hasRole('PROVIDER') and @providerSecurity.isOwner(#id, authentication))")
    public ProviderResponse suspend(@PathVariable Long id) {
        return providerService.suspend(id);
    }
}
