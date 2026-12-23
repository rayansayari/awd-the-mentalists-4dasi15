package com.awd.provider.controller;

import com.awd.provider.dto.ProviderSkillRequest;
import com.awd.provider.dto.ProviderSkillResponse;
import com.awd.provider.service.ProviderSkillService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/providers/{providerId}/skills")
@RequiredArgsConstructor
public class ProviderSkillController {

    private final ProviderSkillService service;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or (hasRole('PROVIDER') and @providerSecurity.isOwner(#providerId, authentication))")
    public ResponseEntity<ProviderSkillResponse> add(@PathVariable Long providerId,
                                                     @Valid @RequestBody ProviderSkillRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.addSkill(providerId, request));
    }

    @GetMapping
    public List<ProviderSkillResponse> getAll(@PathVariable Long providerId) {
        return service.getByProvider(providerId);
    }

    @DeleteMapping("/{skillId}")
    @PreAuthorize("hasRole('ADMIN') or (hasRole('PROVIDER') and @providerSecurity.isOwner(#providerId, authentication))")
    public ResponseEntity<Void> remove(@PathVariable Long providerId, @PathVariable Long skillId) {
        service.removeSkill(providerId, skillId);
        return ResponseEntity.noContent().build();
    }
}
