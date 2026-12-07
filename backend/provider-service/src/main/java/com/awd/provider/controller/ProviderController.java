package com.awd.provider.controller;

import com.awd.provider.dto.ProviderResponse;
import com.awd.provider.dto.ProviderUpdateRequest;
import com.awd.provider.service.ProviderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Plus de POST /api/providers : le compte prestataire est cree dans le User Service
 * (role PROVIDER). Ce controleur gere uniquement le profil rattache a cet utilisateur.
 */
@RestController
@RequestMapping("/api/providers")
@RequiredArgsConstructor
public class ProviderController {

    private final ProviderService providerService;

    @GetMapping
    public List<ProviderResponse> getAll() {
        return providerService.getAll();
    }

    @GetMapping("/{id}")
    public ProviderResponse getById(@PathVariable Long id) {
        return providerService.getProfile(id);
    }

    /** Profil du prestataire lie a un utilisateur ; initialise le profil local au premier appel. */
    @GetMapping("/by-user/{userId}")
    public ProviderResponse getByUserId(@PathVariable Long userId) {
        return providerService.getOrInitByUserId(userId);
    }

    @PutMapping("/{id}")
    public ProviderResponse update(@PathVariable Long id, @Valid @RequestBody ProviderUpdateRequest request) {
        return providerService.updateProfile(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        providerService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/activate")
    public ProviderResponse activate(@PathVariable Long id) {
        return providerService.activate(id);
    }

    @PatchMapping("/{id}/suspend")
    public ProviderResponse suspend(@PathVariable Long id) {
        return providerService.suspend(id);
    }
}
