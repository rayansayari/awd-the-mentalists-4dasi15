package com.awd.provider.service;

import com.awd.provider.client.UserClient;
import com.awd.provider.client.UserInfo;
import com.awd.provider.dto.ProviderResponse;
import com.awd.provider.dto.ProviderUpdateRequest;
import com.awd.provider.entity.Provider;
import com.awd.provider.enums.ProviderStatus;
import com.awd.provider.exception.BadRequestException;
import com.awd.provider.exception.ConflictException;
import com.awd.provider.exception.ResourceNotFoundException;
import com.awd.provider.mapper.ProviderMapper;
import com.awd.provider.repository.ProviderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Logique metier des profils prestataires.
 * L'identite (nom, email...) et la creation du compte viennent du User Service :
 * ce service ne cree PAS de prestataire a partir d'un formulaire, il ne gere que le profil
 * (description, experience, statut) rattache a un utilisateur de role PROVIDER.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class ProviderService {

    private final ProviderRepository providerRepository;
    private final ProviderMapper mapper;
    private final UserClient userClient;

    /**
     * Retourne le profil du prestataire lie a un utilisateur du User Service.
     * Si le profil local n'existe pas encore, il est initialise (PENDING) apres verification
     * aupres du User Service que l'utilisateur existe et a le role PROVIDER.
     */
    public ProviderResponse getOrInitByUserId(Long userId) {
        return providerRepository.findByUserId(userId)
                .map(p -> toResponse(p, userClient.findByIdQuietly(userId).orElse(null)))
                .orElseGet(() -> initFromUser(userId));
    }

    private ProviderResponse initFromUser(Long userId) {
        UserInfo user = userClient.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable avec l'id " + userId));
        if (!user.isProvider()) {
            throw new BadRequestException("L'utilisateur " + userId + " n'a pas le role PROVIDER");
        }
        Provider provider = new Provider();
        provider.setUserId(userId);
        provider.setStatus(ProviderStatus.PENDING);
        return toResponse(providerRepository.save(provider), user);
    }

    @Transactional(readOnly = true)
    public List<ProviderResponse> getAll() {
        return providerRepository.findAll().stream()
                .map(p -> toResponse(p, userClient.findByIdQuietly(p.getUserId()).orElse(null)))
                .toList();
    }

    /** getProfile() */
    @Transactional(readOnly = true)
    public ProviderResponse getProfile(Long id) {
        Provider p = findOrThrow(id);
        return toResponse(p, userClient.findByIdQuietly(p.getUserId()).orElse(null));
    }

    /** updateProfile() : description et experience uniquement. */
    public ProviderResponse updateProfile(Long id, ProviderUpdateRequest request) {
        Provider provider = findOrThrow(id);
        mapper.apply(provider, request);
        Provider saved = providerRepository.save(provider);
        return toResponse(saved, userClient.findByIdQuietly(saved.getUserId()).orElse(null));
    }

    /** Supprime le profil prestataire et (cascade) ses skills, zones et disponibilites. */
    public void delete(Long id) {
        providerRepository.delete(findOrThrow(id));
    }

    public ProviderResponse activate(Long id) {
        Provider provider = findOrThrow(id);
        if (provider.getStatus() == ProviderStatus.ACTIVE) {
            throw new ConflictException("Le prestataire " + id + " est deja ACTIVE");
        }
        provider.activate();
        Provider saved = providerRepository.save(provider);
        return toResponse(saved, userClient.findByIdQuietly(saved.getUserId()).orElse(null));
    }

    public ProviderResponse suspend(Long id) {
        Provider provider = findOrThrow(id);
        if (provider.getStatus() == ProviderStatus.SUSPENDED) {
            throw new ConflictException("Le prestataire " + id + " est deja SUSPENDED");
        }
        provider.suspend();
        Provider saved = providerRepository.save(provider);
        return toResponse(saved, userClient.findByIdQuietly(saved.getUserId()).orElse(null));
    }

    /** Utilise aussi par les autres services pour verifier l'existence d'un Provider. */
    public Provider findOrThrow(Long id) {
        return providerRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Prestataire introuvable avec l'id " + id));
    }

    private ProviderResponse toResponse(Provider p, UserInfo user) {
        return mapper.toResponse(p, user);
    }
}
