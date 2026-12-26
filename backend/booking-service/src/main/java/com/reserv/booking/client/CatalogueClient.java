package com.reserv.booking.client;

import com.reserv.booking.client.dto.CatalogServiceInfo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * Client REST synchrone vers le Service Catalogue (vérification de la prestation et de son tarif).
 */
@Component
public class CatalogueClient {

    private final RestClient restClient;

    public CatalogueClient(@Value("${services.catalogue.url:http://localhost:8082}") String baseUrl) {
        this.restClient = RemoteClientSupport.buildRestClient(baseUrl);
    }

    public Optional<CatalogServiceInfo> findServiceById(Long serviceId) {
        return RemoteClientSupport.getForOptional(
                restClient,
                "Service Catalogue",
                "/api/services/{id}",
                false,
                CatalogServiceInfo.class,
                serviceId
        );
    }
}
