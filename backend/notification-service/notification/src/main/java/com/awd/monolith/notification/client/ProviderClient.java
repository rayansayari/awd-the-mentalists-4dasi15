package com.awd.monolith.notification.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Optional;

/**
 * Events carry the provider id, which is not a user id:
 * the Provider Service gives the user account behind a provider.
 */
@Component
public class ProviderClient {

    private final RestClient restClient;

    public ProviderClient(@Value("${app.services.provider-url}") String providerServiceUrl) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(2));
        requestFactory.setReadTimeout(Duration.ofSeconds(3));
        this.restClient = RestClient.builder().baseUrl(providerServiceUrl).requestFactory(requestFactory).build();
    }

    /**
     * Returns the user id of a provider, or empty if the provider does not exist.
     * Any other failure is thrown, so that the message is retried.
     */
    public Optional<Long> findUserId(Long providerId) {
        try {
            ProviderInfo info = restClient.get()
                    .uri("/api/providers/{id}/booking-info", providerId)
                    .retrieve()
                    .body(ProviderInfo.class);
            return Optional.ofNullable(info).map(ProviderInfo::userId);
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        }
    }

    private record ProviderInfo(Long userId) {
    }
}
