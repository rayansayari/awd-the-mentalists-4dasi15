package com.reserv.booking.event;

import com.reserv.booking.exception.ResourceNotFoundException;
import com.reserv.booking.service.BookingService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PaymentEventListenerTest {

    @Mock
    private BookingService bookingService;

    @InjectMocks
    private PaymentEventListener listener;

    @Test
    @DisplayName("Confirme la réservation à la réception de PaymentSucceeded")
    void confirmsBookingOnPaymentSucceeded() {
        BookingEvent event = BookingEvent.builder()
                .eventId("evt-101")
                .eventType("PaymentSucceeded")
                .data(Map.of("bookingId", 42))
                .build();

        listener.onPaymentEvent(event);

        verify(bookingService).confirmBookingFromPayment(42L);
    }

    @Test
    @DisplayName("Annule la réservation à la réception de PaymentFailed")
    void cancelsBookingOnPaymentFailed() {
        BookingEvent event = BookingEvent.builder()
                .eventId("evt-102")
                .eventType("PaymentFailed")
                .data(Map.of("bookingId", 42L, "reason", "Plafond dépassé"))
                .build();

        listener.onPaymentEvent(event);

        verify(bookingService).cancelBookingFromPayment(42L, "Plafond dépassé");
    }

    @Test
    @DisplayName("Envoie en DLQ si la réservation est introuvable")
    void rejectsToDlqWhenBookingNotFound() {
        BookingEvent event = BookingEvent.builder()
                .eventId("evt-103")
                .eventType("PaymentSucceeded")
                .data(Map.of("bookingId", 999L))
                .build();

        doThrow(new ResourceNotFoundException("Introuvable"))
                .when(bookingService).confirmBookingFromPayment(999L);

        assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener.onPaymentEvent(event));
    }
}
