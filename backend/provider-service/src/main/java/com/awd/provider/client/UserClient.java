package com.awd.provider.client;

import com.awd.provider.exception.ForbiddenException;
import com.awd.provider.exception.ServiceUnavailableException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;

/**
 * Client REST du User Service : source de verite des identites (nom, prenom, email, role).
 * Le header Authorization de la requete entrante est relaye tel quel
 * (le User Service autorise ADMIN ou l'utilisateur lui-meme).
 */
@Slf4j
@Component
public class UserClient {

    private final RestClient restClient;

    public UserClient(@Value("${user.service.url:http://localhost:8081}") String baseUrl) {
        this.restClient = RestClient.create(baseUrl);
    }

    /**
     * Lecture stricte (utilisee pour synchroniser un profil prestataire).
     *
     * @return l'utilisateur, ou vide s'il n'existe pas (404)
     * @throws ForbiddenException          si le User Service refuse l'acces (401/403)
     * @throws ServiceUnavailableException si le User Service est injoignable ou en erreur
     */
    public Optional<UserInfo> findById(Long userId) {
        try {
            return Optional.ofNullable(call(userId));
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden ex) {
            throw new ForbiddenException("Acces refuse par le User Service pour l'utilisateur " + userId);
        } catch (RestClientException ex) {
            log.error("User Service indisponible pour l'utilisateur {} : {}", userId, ex.getMessage());
            throw new ServiceUnavailableException("Le User Service est indisponible, reessayez plus tard");
        }
    }

    /** Lecture tolerante (enrichissement des reponses) : renvoie vide au moindre probleme. */
    public Optional<UserInfo> findByIdQuietly(Long userId) {
        try {
            return Optional.ofNullable(call(userId));
        } catch (RestClientException ex) {
            log.warn("Impossible de lire l'utilisateur {} dans le User Service : {}", userId, ex.getMessage());
            return Optional.empty();
        }
    }

    private UserInfo call(Long userId) {
        return restClient.get()
                .uri("/api/v1/users/{id}", userId)
                .headers(h -> {
                    String auth = currentAuthorization();
                    if (auth != null) {
                        h.set(HttpHeaders.AUTHORIZATION, auth);
                    }
                })
                .retrieve()
                .body(UserInfo.class);
    }

    private String currentAuthorization() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            HttpServletRequest req = sra.getRequest();
            return req.getHeader(HttpHeaders.AUTHORIZATION);
        }
        return null;
    }
}
