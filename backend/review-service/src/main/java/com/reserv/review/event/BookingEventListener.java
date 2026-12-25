package com.reserv.review.event;

import com.reserv.review.config.RabbitConfig;
import com.reserv.review.service.ReviewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consomme booking.completed (exchange awd.events) : une prestation réalisée autorise l'avis du client.
 * Aucun avis n'est créé ici, le client doit le publier explicitement via l'API REST.
 * Toute exception déclenche les nouvelles tentatives, puis l'envoi du message dans la file d'erreur.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BookingEventListener {

    private static final String COMPLETED_STATUS = "COMPLETED";

    private final ReviewService reviewService;

    @RabbitListener(queues = RabbitConfig.BOOKING_COMPLETED_QUEUE)
    public void onBookingCompleted(BookingCompletedEvent event) {
        validate(event);

        BookingCompletedEvent.Data data = event.getData();
        log.info("Événement reçu [routingKey={}, eventId={}, bookingId={}]",
                RabbitConfig.BOOKING_COMPLETED_KEY, event.getEventId(), data.getBookingId());

        reviewService.registerCompletedBooking(data.getBookingId(), data.getClientId(), data.getProviderId());
    }

    private void validate(BookingCompletedEvent event) {
        BookingCompletedEvent.Data data = event.getData();
        if (data == null || data.getBookingId() == null || data.getClientId() == null || data.getProviderId() == null) {
            throw invalid(event, "bookingId, clientId et providerId sont obligatoires");
        }
        if (event.getEventType() != null && !BookingCompletedEvent.EVENT_TYPE.equals(event.getEventType())) {
            throw invalid(event, "type inattendu " + event.getEventType());
        }
        if (data.getStatus() != null && !COMPLETED_STATUS.equalsIgnoreCase(data.getStatus())) {
            throw invalid(event, "statut inattendu " + data.getStatus());
        }
    }

    private IllegalArgumentException invalid(BookingCompletedEvent event, String reason) {
        log.error("Événement {} invalide (eventId={}) : {}",
                RabbitConfig.BOOKING_COMPLETED_KEY, event.getEventId(), reason);
        return new IllegalArgumentException("Événement booking.completed invalide : " + reason);
    }
}
