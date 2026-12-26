package com.reserv.review.client;

import com.reserv.review.exception.ServiceUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

/**
 * Client REST du Booking Service. Permet de vérifier qu'une réservation existe,
 * appartient au bon client et est terminée avant d'autoriser un avis.
 * Appel de secours : la source normale est l'événement booking.completed (RabbitMQ).
 */
@Slf4j
@Component
public class BookingClient {

    private final RestClient restClient;
    private final boolean enabled;

    public BookingClient(
            @Value("${booking.service.url}") String baseUrl,
            @Value("${booking.service.rest-fallback-enabled:true}") boolean enabled
    ) {
        this.restClient = RestClient.create(baseUrl);
        this.enabled = enabled;
    }

    /**
     * Récupère une réservation.
     *
     * @return la réservation, ou vide si le Booking Service répond 404 ou si l'appel de secours est désactivé
     * @throws ServiceUnavailableException si le Booking Service est injoignable ou répond en erreur
     */
    public Optional<BookingInfo> findById(Long bookingId) {
        if (!enabled) {
            return Optional.empty();
        }
        try {
            BookingInfo booking = restClient.get()
                    .uri("/api/bookings/{id}", bookingId)
                    .retrieve()
                    .body(BookingInfo.class);
            return Optional.ofNullable(booking);
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (RestClientException ex) {
            log.error("Booking Service indisponible pour la réservation {} : {}", bookingId, ex.getMessage());
            throw new ServiceUnavailableException("Le Booking Service est indisponible, réessayez plus tard");
        }
    }
}
