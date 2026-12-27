package com.awd.provider.service;

import java.util.Map;
import com.awd.provider.client.UserPublicProfile;
import com.awd.provider.client.UserClient;
import com.awd.provider.client.UserInfo;
import com.awd.provider.dto.AvailabilityResponse;
import com.awd.provider.dto.InterventionZoneResponse;
import com.awd.provider.dto.ProviderBookingInfoResponse;
import com.awd.provider.dto.ProviderCreateRequest;
import com.awd.provider.dto.ProviderEligibilityResponse;
import com.awd.provider.dto.ProviderExistenceResponse;
import com.awd.provider.dto.ProviderPublicProfileResponse;
import com.awd.provider.dto.ProviderResponse;
import com.awd.provider.dto.ProviderSkillResponse;
import com.awd.provider.dto.ProviderUpdateRequest;
import com.awd.provider.entity.InterventionZone;
import com.awd.provider.entity.Provider;
import com.awd.provider.entity.ProviderSkill;
import com.awd.provider.enums.ProviderStatus;
import com.awd.provider.event.ProviderCreatedEvent;
import com.awd.provider.event.ProviderDeletedEvent;
import com.awd.provider.event.ProviderEventData;
import com.awd.provider.event.ProviderUpdatedEvent;
import com.awd.provider.exception.BadRequestException;
import com.awd.provider.exception.ConflictException;
import com.awd.provider.exception.ResourceNotFoundException;
import com.awd.provider.mapper.AvailabilityMapper;
import com.awd.provider.mapper.InterventionZoneMapper;
import com.awd.provider.mapper.ProviderMapper;
import com.awd.provider.mapper.ProviderSkillMapper;
import com.awd.provider.repository.AvailabilityRepository;
import com.awd.provider.repository.InterventionZoneRepository;
import com.awd.provider.repository.ProviderRepository;
import com.awd.provider.repository.ProviderSkillRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
    private final ProviderSkillRepository providerSkillRepository;
    private final InterventionZoneRepository zoneRepository;
    private final AvailabilityRepository availabilityRepository;
    private final ProviderMapper mapper;
    private final ProviderSkillMapper skillMapper;
    private final InterventionZoneMapper zoneMapper;
    private final AvailabilityMapper availabilityMapper;
    private final UserClient userClient;
    private final ApplicationEventPublisher applicationEventPublisher;

    public record ProviderInitResult(ProviderResponse response, boolean created) {}

    /**
     * Lecture seule du profil prestataire lie a un utilisateur du User Service.
     * Ne cree jamais de ressource sur un appel GET : leve 404 si le profil n'existe pas.
     */
    @Transactional(readOnly = true)
    public ProviderResponse getByUserId(Long userId) {
        Provider provider = providerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Prestataire introuvable pour l'utilisateur " + userId));
        return toResponse(provider, userClient.findByIdQuietly(userId).orElse(null));
    }

    /**
     * Cree un profil prestataire (PENDING) apres verification de l'utilisateur dans le User Service.
     * Rejette les doublons avec 409 Conflict.
     */
    public ProviderResponse createProvider(ProviderCreateRequest request) {
        if (providerRepository.findByUserId(request.userId()).isPresent()) {
            throw new ConflictException("Un profil prestataire existe deja pour l'utilisateur " + request.userId());
        }
        return initFromUser(request.userId(), request.description(), request.experienceYears());
    }

    /**
     * Initialise le profil prestataire pour userId s'il est absent (201),
     * ou retourne le profil existant sans re-emettre ProviderCreatedEvent (200).
     */
    public ProviderInitResult initOrGetByUserId(Long userId) {
        return providerRepository.findByUserId(userId)
                .map(p -> new ProviderInitResult(
                        toResponse(p, userClient.findByIdQuietly(userId).orElse(null)),
                        false))
                .orElseGet(() -> new ProviderInitResult(initFromUser(userId, null, null), true));
    }

    private ProviderResponse initFromUser(Long userId, String description, Integer experienceYears) {
        UserInfo user = userClient.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable avec l'id " + userId));
        if (!user.isProvider()) {
            throw new BadRequestException("L'utilisateur " + userId + " n'a pas le role PROVIDER");
        }
        Provider provider = new Provider();
        provider.setUserId(userId);
        provider.setDescription(description);
        provider.setExperienceYears(experienceYears);
        provider.setStatus(ProviderStatus.PENDING);
        Provider saved = providerRepository.saveAndFlush(provider);
        applicationEventPublisher.publishEvent(ProviderCreatedEvent.of(saved.getId(), buildEventData(saved, user)));
        return toResponse(saved, user);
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

    /** Vue consolidee pour Booking Service : statut, competences, zones et disponibilites. */
    @Transactional(readOnly = true)
    public ProviderBookingInfoResponse getBookingInfo(Long id) {
        Provider p = findOrThrow(id);
        List<ProviderSkillResponse> skills = providerSkillRepository.findByProviderId(id).stream()
                .map(skillMapper::toResponse)
                .toList();
        List<InterventionZoneResponse> zones = zoneRepository.findByProviderId(id).stream()
                .map(zoneMapper::toResponse)
                .toList();
        List<AvailabilityResponse> availabilities = availabilityRepository.findByProviderId(id).stream()
                .map(availabilityMapper::toResponse)
                .toList();
        return new ProviderBookingInfoResponse(
                p.getId(),
                p.getUserId(),
                p.getStatus(),
                p.getStatus() == ProviderStatus.ACTIVE,
                skills,
                zones,
                availabilities
        );
    }

    /** Verification rapide d'existence et de statut pour les services consommateurs. */
    @Transactional(readOnly = true)
    public ProviderExistenceResponse checkExists(Long id) {
        return providerRepository.findById(id)
                .map(p -> new ProviderExistenceResponse(p.getId(), true, p.getStatus()))
                .orElseGet(() -> new ProviderExistenceResponse(id, false, null));
    }

    /** Verifie l'eligibilite d'un prestataire (ACTIVE + competence + zone). */
    @Transactional(readOnly = true)
    public ProviderEligibilityResponse checkEligibility(Long id, Long skillId, String city) {
        Provider p = findOrThrow(id);
        boolean skillMatched = skillId == null || providerSkillRepository.existsByProviderIdAndSkillId(id, skillId);
        boolean zoneMatched = city == null || city.isBlank() || zoneRepository.findByProviderId(id).stream()
                .anyMatch(z -> city.equalsIgnoreCase(z.getCity()));
        boolean eligible = p.getStatus() == ProviderStatus.ACTIVE && skillMatched && zoneMatched;
        return new ProviderEligibilityResponse(p.getId(), eligible, p.getStatus(), skillMatched, zoneMatched);
    }

    /** Profil public sans donnees sensibles (destine notamment au Review Service). */
    @Transactional(readOnly = true)
    public ProviderPublicProfileResponse getPublicProfile(Long id) {
        return toPublicProfiles(List.of(findOrThrow(id))).get(0);
    }

    /** Annuaire public : uniquement les prestataires ACTIVE, sans email ni autre donnee privee. */
    @Transactional(readOnly = true)
    public List<ProviderPublicProfileResponse> getPublicProviders() {
        return toPublicProfiles(providerRepository.findByStatusOrderByIdAsc(ProviderStatus.ACTIVE));
    }

    private List<ProviderPublicProfileResponse> toPublicProfiles(List<Provider> providers) {
        Map<Long, UserPublicProfile> identities = userClient.findPublicProfilesQuietly(
                providers.stream().map(Provider::getUserId).toList());
        return providers.stream()
                .map(p -> toPublicProfile(p, identities.get(p.getUserId())))
                .toList();
    }

    private ProviderPublicProfileResponse toPublicProfile(Provider p, UserPublicProfile identity) {
        List<String> skillNames = providerSkillRepository.findByProviderId(p.getId()).stream()
                .map(ps -> ps.getSkill().getName())
                .toList();
        List<String> zoneCities = zoneRepository.findByProviderId(p.getId()).stream()
                .map(InterventionZone::getCity)
                .distinct()
                .toList();
        return new ProviderPublicProfileResponse(
                p.getId(),
                p.getUserId(),
                identity == null
                        ? resolveProfessionalName(p, null, null)
                        : resolveProfessionalName(p, identity.name(), identity.lastname()),
                p.getDescription(),
                p.getExperienceYears(),
                p.getStatus(),
                skillNames,
                zoneCities
        );
    }

    private String resolveProfessionalName(Provider p, UserInfo user) {
        return user == null
                ? resolveProfessionalName(p, null, null)
                : resolveProfessionalName(p, user.name(), user.lastname());
    }

    private String resolveProfessionalName(Provider p, String name, String lastname) {
        String fullName = Stream.of(name, lastname)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.joining(" "));
        return fullName.isEmpty() ? "Provider #" + p.getId() : fullName;
    }

    /** updateProfile() : description et experience uniquement. */
    public ProviderResponse updateProfile(Long id, ProviderUpdateRequest request) {
        Provider provider = findOrThrow(id);
        mapper.apply(provider, request);
        Provider saved = providerRepository.saveAndFlush(provider);
        UserInfo user = userClient.findByIdQuietly(saved.getUserId()).orElse(null);
        applicationEventPublisher.publishEvent(ProviderUpdatedEvent.of(saved.getId(), buildEventData(saved, user)));
        return toResponse(saved, user);
    }

    /** Supprime le profil prestataire et (cascade) ses skills, zones et disponibilites. */
    public void delete(Long id) {
        Provider provider = findOrThrow(id);
        UserInfo user = userClient.findByIdQuietly(provider.getUserId()).orElse(null);
        ProviderEventData snapshot = buildEventData(provider, user);
        providerRepository.delete(provider);
        providerRepository.flush();
        applicationEventPublisher.publishEvent(ProviderDeletedEvent.of(id, snapshot));
    }

    public ProviderResponse activate(Long id) {
        Provider provider = findOrThrow(id);
        if (provider.getStatus() == ProviderStatus.ACTIVE) {
            throw new ConflictException("Le prestataire " + id + " est deja ACTIVE");
        }
        provider.activate();
        Provider saved = providerRepository.saveAndFlush(provider);
        UserInfo user = userClient.findByIdQuietly(saved.getUserId()).orElse(null);
        applicationEventPublisher.publishEvent(ProviderUpdatedEvent.of(saved.getId(), buildEventData(saved, user)));
        return toResponse(saved, user);
    }

    public ProviderResponse suspend(Long id) {
        Provider provider = findOrThrow(id);
        if (provider.getStatus() == ProviderStatus.SUSPENDED) {
            throw new ConflictException("Le prestataire " + id + " est deja SUSPENDED");
        }
        provider.suspend();
        Provider saved = providerRepository.saveAndFlush(provider);
        UserInfo user = userClient.findByIdQuietly(saved.getUserId()).orElse(null);
        applicationEventPublisher.publishEvent(ProviderUpdatedEvent.of(saved.getId(), buildEventData(saved, user)));
        return toResponse(saved, user);
    }

    /** Publie un evenement de mise a jour (appele lorsque competences ou zones changent). */
    public void publishProviderUpdated(Long providerId) {
        Provider provider = findOrThrow(providerId);
        UserInfo user = userClient.findByIdQuietly(provider.getUserId()).orElse(null);
        applicationEventPublisher.publishEvent(ProviderUpdatedEvent.of(provider.getId(), buildEventData(provider, user)));
    }

    private ProviderEventData buildEventData(Provider provider, UserInfo user) {
        List<ProviderSkill> providerSkills = providerSkillRepository.findByProviderId(provider.getId());
        List<Long> skillIds = providerSkills.stream().map(ps -> ps.getSkill().getId()).toList();
        List<String> skillNames = providerSkills.stream().map(ps -> ps.getSkill().getName()).toList();
        List<String> serviceZones = zoneRepository.findByProviderId(provider.getId()).stream()
                .map(InterventionZone::getCity)
                .distinct()
                .toList();
        String primaryZone = serviceZones.isEmpty() ? null : serviceZones.get(0);
        return new ProviderEventData(
                provider.getUserId(),
                resolveProfessionalName(provider, user),
                provider.getDescription(),
                provider.getExperienceYears(),
                skillIds,
                skillNames,
                primaryZone,
                serviceZones,
                provider.getStatus() == null ? null : provider.getStatus().name()
        );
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
