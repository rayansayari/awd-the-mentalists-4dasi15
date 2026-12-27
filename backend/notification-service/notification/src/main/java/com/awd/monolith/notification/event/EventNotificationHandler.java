package com.awd.monolith.notification.event;

import com.awd.monolith.notification.client.ProviderClient;
import com.awd.monolith.notification.entity.NotificationCategory;
import com.awd.monolith.notification.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Turns business events into notifications for the client and, when concerned, the professional.
 */
@Component
public class EventNotificationHandler {

    private static final Logger log = LoggerFactory.getLogger(EventNotificationHandler.class);
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final NotificationService notificationService;
    private final ProviderClient providerClient;

    public EventNotificationHandler(NotificationService notificationService, ProviderClient providerClient) {
        this.notificationService = notificationService;
        this.providerClient = providerClient;
    }

    public void handle(DomainEvent event) {
        if (event.eventId() == null || event.eventType() == null || event.data() == null) {
            throw new IllegalArgumentException("Invalid event envelope: " + event);
        }
        Map<String, Object> data = event.data();
        String booking = "la réservation n°" + data.get("bookingId");
        switch (event.eventType()) {
            case "BookingCreated" -> {
                notifyClient(event, NotificationCategory.BOOKING_CREATED, "Réservation en attente de paiement",
                        "Votre réservation n°" + data.get("bookingId") + schedule(data)
                                + " est enregistrée. Réglez-la pour la confirmer.");
                notifyProvider(event, NotificationCategory.BOOKING_CREATED, "Nouvelle demande de réservation",
                        "Vous avez reçu " + booking + schedule(data) + ". Elle est en attente de paiement.");
            }
            case "BookingConfirmed" -> {
                notifyClient(event, NotificationCategory.BOOKING_CONFIRMED, "Réservation confirmée",
                        "Votre réservation n°" + data.get("bookingId") + schedule(data) + " est confirmée.");
                notifyProvider(event, NotificationCategory.BOOKING_CONFIRMED, "Réservation confirmée",
                        "Le créneau de " + booking + schedule(data) + " est confirmé.");
            }
            case "BookingCancelled" -> {
                notifyClient(event, NotificationCategory.BOOKING_CANCELLED, "Réservation annulée",
                        "Votre réservation n°" + data.get("bookingId") + " a été annulée." + reason(data));
                notifyProvider(event, NotificationCategory.BOOKING_CANCELLED, "Réservation annulée",
                        "L'annulation de " + booking + " libère votre créneau." + reason(data));
            }
            case "BookingCompleted" -> notifyClient(event, NotificationCategory.BOOKING_COMPLETED,
                    "Prestation réalisée",
                    "Votre réservation n°" + data.get("bookingId") + " est terminée. Donnez votre avis sur la prestation.");
            case "PaymentSucceeded" -> notifyClient(event, NotificationCategory.PAYMENT_SUCCEEDED,
                    "Paiement confirmé",
                    "Votre paiement de " + amount(data, "amount") + " pour " + booking + " a bien été reçu.");
            case "PaymentFailed" -> notifyClient(event, NotificationCategory.PAYMENT_FAILED,
                    "Paiement refusé",
                    "Votre paiement de " + amount(data, "amount") + " pour " + booking + " a été refusé." + reason(data));
            case "PaymentRefunded" -> notifyClient(event, NotificationCategory.PAYMENT_REFUNDED,
                    "Remboursement effectué",
                    "Un remboursement de " + amount(data, "refundAmount") + " a été effectué pour " + booking + ".");
            default -> log.debug("Event ignored: type={}, eventId={}", event.eventType(), event.eventId());
        }
    }

    public void handle(UserEvent event) {
        if (!"USER_CREATED".equals(event.eventType())) {
            return;
        }
        if (event.eventId() == null || event.userId() == null) {
            throw new IllegalArgumentException("Invalid user event: " + event);
        }
        String name = event.name() == null || event.name().isBlank() ? "" : " " + event.name().trim();
        notificationService.notifyFromEvent(new NotificationMessage(event.eventId(), event.userId(),
                NotificationCategory.ACCOUNT_CREATED, null, "Bienvenue sur RE'SERV",
                "Bonjour" + name + ", votre compte a bien été créé."));
    }

    private void notifyClient(DomainEvent event, NotificationCategory category, String title, String message) {
        send(event, requiredId(event, "clientId"), category, title, message);
    }

    private void notifyProvider(DomainEvent event, NotificationCategory category, String title, String message) {
        Long providerId = requiredId(event, "providerId");
        providerClient.findUserId(providerId).ifPresentOrElse(
                userId -> send(event, userId, category, title, message),
                () -> log.warn("Provider {} not found, professional not notified: eventId={}", providerId, event.eventId()));
    }

    private void send(DomainEvent event, Long userId, NotificationCategory category, String title, String message) {
        notificationService.notifyFromEvent(new NotificationMessage(
                event.eventId(), userId, category, requiredId(event, "bookingId"), title, message));
    }

    private static Long requiredId(DomainEvent event, String key) {
        if (event.data().get(key) instanceof Number number) {
            return number.longValue();
        }
        throw new IllegalArgumentException("Missing " + key + " in event " + event.eventId());
    }

    /** " du 28/12/2026 à 10:00", or an empty text if the event has no schedule. */
    private static String schedule(Map<String, Object> data) {
        if (data.get("bookingDate") == null) {
            return "";
        }
        String text = " du " + LocalDate.parse(data.get("bookingDate").toString()).format(DATE_FORMAT);
        Object start = data.get("startTime");
        return start == null ? text : text + " à " + start.toString().substring(0, 5);
    }

    private static String amount(Map<String, Object> data, String key) {
        Object currency = data.get("currency");
        return new BigDecimal(String.valueOf(data.get(key))).setScale(3, RoundingMode.HALF_UP).toPlainString()
                + " " + (currency == null ? "TND" : currency);
    }

    private static String reason(Map<String, Object> data) {
        Object reason = data.get("reason");
        return reason == null || reason.toString().isBlank() ? "" : " Motif : " + reason;
    }
}
