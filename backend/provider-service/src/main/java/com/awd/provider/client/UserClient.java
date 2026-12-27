package com.awd.provider.client;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import com.awd.provider.exception.BadRequestException;
import com.awd.provider.exception.ForbiddenException;
import com.awd.provider.exception.ResourceNotFoundException;
import com.awd.provider.exception.ServiceUnavailableException;
import feign.FeignException;
import feign.codec.DecodeException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Adaptateur du client User Service (via OpenFeign) : source de verite des identites.
 * Relaye automatiquement le header Authorization via FeignConfig.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserClient {

    private final UserFeignClient userFeignClient;

    /**
     * Lecture stricte (utilisee pour verifier et initialiser un profil prestataire).
     *
     * @return l'utilisateur, ou vide s'il n'existe pas (404)
     * @throws ForbiddenException          si le User Service refuse l'acces (401/403)
     * @throws BadRequestException         si la requete est invalide (400)
     * @throws ServiceUnavailableException si le User Service est injoignable, timeout ou en erreur 5xx
     */
    public Optional<UserInfo> findById(Long userId) {
        try {
            return Optional.ofNullable(userFeignClient.getUserById(userId));
        } catch (ResourceNotFoundException ex) {
            return Optional.empty();
        } catch (ForbiddenException | BadRequestException ex) {
            throw ex;
        } catch (ServiceUnavailableException | DecodeException ex) {
            log.error("Erreur User Service pour l'utilisateur {} : {}", userId, ex.getMessage());
            throw ex;
        } catch (FeignException ex) {
            log.error("Erreur Feign vers User Service pour l'utilisateur {} : {}", userId, ex.getMessage());
            throw new ServiceUnavailableException("Le User Service est indisponible, reessayez plus tard");
        }
    }

    /** Lecture tolerante (enrichissement des reponses) : renvoie vide au moindre probleme. */
    public Optional<UserInfo> findByIdQuietly(Long userId) {
        try {
            return Optional.ofNullable(userFeignClient.getUserById(userId));
        } catch (RuntimeException ex) {
            log.warn("Impossible de lire l'utilisateur {} dans le User Service : {}", userId, ex.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Identites publiques des prestataires, indexees par userId. Lisible par tout utilisateur connecte,
     * contrairement a /api/v1/users/{id}. En cas d'erreur, renvoie une map vide : l'affichage reste possible sans le nom.
     */
    public Map<Long, UserPublicProfile> findPublicProfilesQuietly(List<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        try {
            return userFeignClient.getPublicProfiles(userIds).stream()
                    .collect(Collectors.toMap(UserPublicProfile::id, Function.identity()));
        } catch (RuntimeException ex) {
            log.warn("Impossible de lire les profils publics {} dans le User Service : {}", userIds, ex.getMessage());
            return Map.of();
        }
    }
}
