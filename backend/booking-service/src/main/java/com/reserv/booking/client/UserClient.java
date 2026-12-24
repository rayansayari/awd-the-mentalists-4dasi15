package com.reserv.booking.client;

import com.reserv.booking.client.dto.UserInfo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * Client REST synchrone vers le User Service (vérification d'identité et du rôle client).
 * Relaye automatiquement le header Authorization Bearer de la requête entrante.
 */
@Component
public class UserClient {

    private final RestClient restClient;

    public UserClient(@Value("${services.user.url:http://localhost:8081}") String baseUrl) {
        this.restClient = RemoteClientSupport.buildRestClient(baseUrl);
    }

    public Optional<UserInfo> findById(Long userId) {
        return RemoteClientSupport.getForOptional(
                restClient,
                "User Service",
                "/api/v1/users/{id}",
                true,
                UserInfo.class,
                userId
        );
    }
}
