package com.awd.provider.client;

import com.awd.provider.exception.BadRequestException;
import com.awd.provider.exception.ResourceNotFoundException;
import com.awd.provider.exception.ServiceUnavailableException;
import feign.FeignException;
import feign.codec.DecodeException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Adaptateur OpenFeign vers le Service Catalog.
 * Permet de consulter les prestations/categories disponibles et de valider qu'une
 * competence associee a un prestataire correspond bien a une reference du catalogue.
 */
@Slf4j
@Component
public class ServiceCatalogClient {

    private final ServiceCatalogFeignClient catalogFeignClient;
    private final boolean validationEnabled;

    public ServiceCatalogClient(
            ServiceCatalogFeignClient catalogFeignClient,
            @Value("${service-catalog.validation-enabled:true}") boolean validationEnabled) {
        this.catalogFeignClient = catalogFeignClient;
        this.validationEnabled = validationEnabled;
    }

    public List<CatalogServiceDto> getAvailableServices() {
        try {
            List<CatalogServiceDto> services = catalogFeignClient.getServices(false);
            return services == null ? Collections.emptyList() : services;
        } catch (ServiceUnavailableException | DecodeException ex) {
            log.error("Service Catalog en erreur lors de la lecture des services : {}", ex.getMessage());
            throw ex;
        } catch (FeignException ex) {
            log.error("Erreur Feign vers Service Catalog (/api/services) : {}", ex.getMessage());
            throw new ServiceUnavailableException("Le Service Catalog est indisponible, reessayez plus tard");
        }
    }

    public List<CatalogCategoryDto> getCategories() {
        try {
            List<CatalogCategoryDto> categories = catalogFeignClient.getCategories();
            return categories == null ? Collections.emptyList() : categories;
        } catch (ServiceUnavailableException | DecodeException ex) {
            log.error("Service Catalog en erreur lors de la lecture des categories : {}", ex.getMessage());
            throw ex;
        } catch (FeignException ex) {
            log.error("Erreur Feign vers Service Catalog (/api/categories) : {}", ex.getMessage());
            throw new ServiceUnavailableException("Le Service Catalog est indisponible, reessayez plus tard");
        }
    }

    public Optional<CatalogServiceDto> findServiceById(Long serviceId) {
        try {
            return Optional.ofNullable(catalogFeignClient.getServiceById(serviceId));
        } catch (ResourceNotFoundException ex) {
            return Optional.empty();
        } catch (ServiceUnavailableException | DecodeException ex) {
            log.error("Service Catalog en erreur pour le service {} : {}", serviceId, ex.getMessage());
            throw ex;
        } catch (FeignException ex) {
            log.error("Erreur Feign vers Service Catalog (/api/services/{}) : {}", serviceId, ex.getMessage());
            throw new ServiceUnavailableException("Le Service Catalog est indisponible, reessayez plus tard");
        }
    }

    /**
     * Verifie qu'une competence existe et est active dans le Service Catalog
     * (correspondance par ID de prestation disponible ou par nom de prestation/categorie).
     */
    public void verifySkillExistsInCatalog(Long skillId, String skillName) {
        if (!validationEnabled) {
            log.debug("Validation Service Catalog desactivee par configuration");
            return;
        }

        Optional<CatalogServiceDto> directMatch = findServiceById(skillId);
        if (directMatch.isPresent()) {
            if (!directMatch.get().isAvailable()) {
                throw new BadRequestException("La competence reference une prestation indisponible dans le Service Catalog (id=" + skillId + ")");
            }
            return;
        }

        if (skillName != null && !skillName.isBlank()) {
            boolean matchesService = getAvailableServices().stream()
                    .anyMatch(s -> skillName.equalsIgnoreCase(s.name()));
            if (matchesService) {
                return;
            }
            boolean matchesCategory = getCategories().stream()
                    .anyMatch(c -> skillName.equalsIgnoreCase(c.name()));
            if (matchesCategory) {
                return;
            }
        }

        throw new BadRequestException("Reference de competence invalide : introuvable dans le Service Catalog (skillId="
                + skillId + ", name=" + skillName + ")");
    }
}
