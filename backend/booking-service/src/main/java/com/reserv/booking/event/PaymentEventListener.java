package com.reserv.booking.event;

import com.reserv.booking.exception.ResourceNotFoundException;
import com.reserv.booking.service.BookingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Consommateur RabbitMQ des événements de paiement ({@code PaymentSucceeded} et {@code PaymentFailed})
 * publiés par le Payment Service sur l'exchange {@code awd.events}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentEventListener {

    private final BookingService bookingService;

    @RabbitListener(queues = "${app.rabbitmq.payment-queue:booking.payment.queue}")
    public void onPaymentEvent(BookingEvent event) {
        if (event == null || event.getEventType() == null || event.getData() == null) {
            log.warn("Événement de paiement ignoré car incomplet : {}", event);
            return;
        }

        Long bookingId = extractBookingId(event.getData());
        if (bookingId == null) {
            throw new AmqpRejectAndDontRequeueException(
                    "Événement de paiement sans bookingId valide : eventId=" + event.getEventId());
        }

        String normalizedType = event.getEventType().trim();
        try {
            if ("PaymentSucceeded".equalsIgnoreCase(normalizedType)
                    || "PAYMENT_SUCCEEDED".equalsIgnoreCase(normalizedType)) {
                log.info("Traitement PaymentSucceeded pour bookingId={} (eventId={})", bookingId, event.getEventId());
                bookingService.confirmBookingFromPayment(bookingId);
            } else if ("PaymentFailed".equalsIgnoreCase(normalizedType)
                    || "PAYMENT_FAILED".equalsIgnoreCase(normalizedType)) {
                String reason = extractReason(event.getData());
                log.info("Traitement PaymentFailed pour bookingId={} (eventId={})", bookingId, event.getEventId());
                bookingService.cancelBookingFromPayment(bookingId, reason);
            } else {
                log.debug("Événement ignoré sur booking.payment.queue : eventType={}", normalizedType);
            }
        } catch (ResourceNotFoundException ex) {
            throw new AmqpRejectAndDontRequeueException(
                    "Réservation introuvable pour l'événement de paiement : bookingId=" + bookingId, ex);
        }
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
        return "Échec du paiement";
    }
}
