package com.awd.monolith.notification.event;

import com.awd.monolith.notification.client.ProviderClient;
import com.awd.monolith.notification.entity.NotificationCategory;
import com.awd.monolith.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventNotificationHandlerTest {

    private static final Map<String, Object> DATA = Map.of(
            "bookingId", 42, "clientId", 7, "providerId", 3,
            "bookingDate", "2026-12-28", "startTime", "10:00:00",
            "amount", 25.0, "refundAmount", 12.5, "currency", "TND", "reason", "Carte expirée");

    @Mock
    private NotificationService notificationService;

    @Mock
    private ProviderClient providerClient;

    @InjectMocks
    private EventNotificationHandler handler;

    private List<NotificationMessage> sent(int count) {
        ArgumentCaptor<NotificationMessage> captor = ArgumentCaptor.forClass(NotificationMessage.class);
        verify(notificationService, times(count)).notifyFromEvent(captor.capture());
        return captor.getAllValues();
    }

    @ParameterizedTest
    @CsvSource({
            "BookingCreated, BOOKING_CREATED",
            "BookingConfirmed, BOOKING_CONFIRMED",
            "BookingCancelled, BOOKING_CANCELLED"
    })
    void bookingEventsNotifyTheClientAndTheUserBehindTheProvider(String eventType, NotificationCategory category) {
        when(providerClient.findUserId(3L)).thenReturn(Optional.of(900L));

        handler.handle(new DomainEvent("evt-1", eventType, DATA));

        List<NotificationMessage> messages = sent(2);
        assertThat(messages).extracting(NotificationMessage::userId).containsExactly(7L, 900L);
        assertThat(messages).allSatisfy(m -> {
            assertThat(m.category()).isEqualTo(category);
            assertThat(m.referenceId()).isEqualTo(42L);
            assertThat(m.eventId()).isEqualTo("evt-1");
        });
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "BookingCompleted | BOOKING_COMPLETED | Votre réservation n°42 est terminée. Donnez votre avis sur la prestation.",
            "PaymentSucceeded | PAYMENT_SUCCEEDED | Votre paiement de 25.000 TND pour la réservation n°42 a bien été reçu.",
            "PaymentFailed | PAYMENT_FAILED | Votre paiement de 25.000 TND pour la réservation n°42 a été refusé. Motif : Carte expirée",
            "PaymentRefunded | PAYMENT_REFUNDED | Un remboursement de 12.500 TND a été effectué pour la réservation n°42."
    })
    void otherEventsNotifyOnlyTheClient(String eventType, NotificationCategory category, String message) {
        handler.handle(new DomainEvent("evt-2", eventType, DATA));

        NotificationMessage sent = sent(1).get(0);
        assertThat(sent.userId()).isEqualTo(7L);
        assertThat(sent.category()).isEqualTo(category);
        assertThat(sent.message()).isEqualTo(message);
        verifyNoInteractions(providerClient);
    }

    @Test
    void unknownProviderDoesNotPreventTheClientNotification() {
        when(providerClient.findUserId(3L)).thenReturn(Optional.empty());

        handler.handle(new DomainEvent("evt-3", "BookingConfirmed", DATA));

        assertThat(sent(1).get(0).message()).isEqualTo("Votre réservation n°42 du 28/12/2026 à 10:00 est confirmée.");
    }

    @Test
    void userCreatedSendsAWelcomeNotification() {
        handler.handle(new UserEvent("evt-4", "USER_CREATED", 7L, "Sami"));

        NotificationMessage sent = sent(1).get(0);
        assertThat(sent.category()).isEqualTo(NotificationCategory.ACCOUNT_CREATED);
        assertThat(sent.message()).isEqualTo("Bonjour Sami, votre compte a bien été créé.");
    }

    @Test
    void otherEventsAreIgnored() {
        handler.handle(new UserEvent("evt-5", "USER_UPDATED", 7L, "Sami"));
        handler.handle(new DomainEvent("evt-6", "BookingArchived", DATA));

        verifyNoInteractions(notificationService, providerClient);
    }

    @Test
    void invalidEventsAreRejected() {
        assertThatThrownBy(() -> handler.handle(new DomainEvent(null, "BookingCreated", DATA)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> handler.handle(new DomainEvent("evt-7", "BookingCompleted", Map.of("bookingId", 42))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("clientId");
    }
}
