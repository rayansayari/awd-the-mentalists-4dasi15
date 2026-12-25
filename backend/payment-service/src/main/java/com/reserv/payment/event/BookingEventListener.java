package com.reserv.payment.event;

import com.reserv.payment.service.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consommateur RabbitMQ de l'événement BookingCancelled publié par booking-service sur awd.events.
 * Déclenche un remboursement automatique (idempotent) si la réservation avait un paiement réussi.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BookingEventListener {

    private final PaymentService paymentService;

    @RabbitListener(queues = "${app.rabbitmq.booking-events-queue:payment.booking-events.queue}")
    public void onBookingEvent(PaymentEvent event) {
        if (event == null || event.getEventType() == null || event.getData() == null) {
            log.warn("Événement de réservation ignoré car incomplet : {}", event);
            return;
        }

        String normalizedType = event.getEventType().trim();
        if (!"BookingCancelled".equalsIgnoreCase(normalizedType)
                && !"BOOKING_CANCELLED".equalsIgnoreCase(normalizedType)) {
            log.debug("Événement ignoré sur payment.booking-events.queue : eventType={}", normalizedType);
            return;
        }

        Long bookingId = extractBookingId(event.getData());
        if (bookingId == null) {
            throw new AmqpRejectAndDontRequeueException(
                    "Événement BookingCancelled sans bookingId valide : eventId=" + event.getEventId());
        }

        String reason = extractReason(event.getData());
        log.info("Traitement BookingCancelled pour bookingId={} (eventId={})", bookingId, event.getEventId());
        paymentService.refundByBookingId(bookingId, reason);
    }

    private Long extractBookingId(Map<String, Object> data) {
        Object rawId = data.get("bookingId");
        if (rawId instanceof Number number) {
            return number.longValue();
        }
        if (rawId instanceof String str && !str.isBlank()) {
            try {
                return Long.parseLong(str.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private String extractReason(Map<String, Object> data) {
        Object rawReason = data.get("reason");
        if (rawReason instanceof String str && !str.isBlank()) {
            return str.trim();
        }
        return "Annulation de la réservation";
    }
}