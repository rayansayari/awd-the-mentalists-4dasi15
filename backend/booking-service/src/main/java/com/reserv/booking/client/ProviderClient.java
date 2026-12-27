package com.reserv.booking.client;

import com.reserv.booking.client.dto.ProviderPublicProfile;
import com.reserv.booking.client.dto.ProviderBookingInfo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * Client REST synchrone vers le Provider Service (vérification du statut et des disponibilités du prestataire).
 */
@Component
public class ProviderClient {

    private final RestClient restClient;

    public ProviderClient(@Value("${services.provider.url:http://localhost:8083}") String baseUrl) {
        this.restClient = RemoteClientSupport.buildRestClient(baseUrl);
    }

    public Optional<ProviderBookingInfo> findBookingInfo(Long providerId) {
        return RemoteClientSupport.getForOptional(
                restClient,
                "Provider Service",
                "/api/providers/{id}/booking-info",
                false,
                ProviderBookingInfo.class,
                providerId
        );
    }

    public Optional<ProviderPublicProfile> findPublicProfile(Long providerId) {
        return RemoteClientSupport.getForOptional(
                restClient,
                "Provider Service",
                "/api/providers/{id}/public-profile",
                true,
                ProviderPublicProfile.class,
                providerId
        );
    }
}
