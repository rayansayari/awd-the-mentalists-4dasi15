package com.reserv.booking.client;

import com.reserv.booking.exception.ForbiddenException;
import com.reserv.booking.exception.InvalidBookingException;
import com.reserv.booking.exception.ServiceUnavailableException;
import com.reserv.booking.exception.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Duration;
import java.util.Optional;

/**
 * Utilitaire partagé pour la création de {@link RestClient} et la traduction uniforme des erreurs HTTP distantes.
 */
@Slf4j
final class RemoteClientSupport {

    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);

    private RemoteClientSupport() {
    }

    static RestClient buildRestClient(String baseUrl) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    static <T> Optional<T> getForOptional(
            RestClient restClient,
            String serviceName,
            String uriTemplate,
            boolean forwardBearerToken,
            Class<T> responseType,
            Object... uriVariables
    ) {
        try {
            RestClient.RequestHeadersSpec<?> spec = restClient.get().uri(uriTemplate, uriVariables);
            if (forwardBearerToken) {
                extractBearerToken().ifPresent(token -> spec.header(HttpHeaders.AUTHORIZATION, token));
            }
            return Optional.ofNullable(spec.retrieve().body(responseType));
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (HttpClientErrorException.Unauthorized ex) {
            throw new UnauthorizedException("Authentification requise ou jeton invalide pour " + serviceName);
        } catch (HttpClientErrorException.Forbidden ex) {
            throw new ForbiddenException("Accès refusé par le " + serviceName);
        } catch (HttpClientErrorException.BadRequest ex) {
            throw new InvalidBookingException("Requête invalide auprès du " + serviceName);
        } catch (HttpStatusCodeException ex) {
            log.error("{} a répondu avec une erreur HTTP {} : {}", serviceName, ex.getStatusCode(), ex.getMessage());
            throw new ServiceUnavailableException("Le " + serviceName + " est temporairement indisponible");
        } catch (RestClientException ex) {
            log.error("{} injoignable : {}", serviceName, ex.getMessage());
            throw new ServiceUnavailableException("Le " + serviceName + " est indisponible, réessayez plus tard");
        }
    }

    private static Optional<String> extractBearerToken() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            HttpServletRequest request = servletAttributes.getRequest();
            String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (authHeader != null && authHeader.regionMatches(true, 0, "Bearer ", 0, 7)
                    && authHeader.trim().length() > 7) {
                return Optional.of(authHeader.trim());
            }
        }
        return Optional.empty();
    }
}
