package com.reserv.payment.event;

import com.reserv.payment.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class BookingEventListenerTest {

    @Mock
    private PaymentService paymentService;

    @InjectMocks
    private BookingEventListener listener;

    @Test
    void refundsPaymentOnBookingCancelled() {
        PaymentEvent event = PaymentEvent.builder()
                .eventId("evt-1")
                .eventType("BookingCancelled")
                .data(Map.of("bookingId", 42, "reason", "Client a annulé"))
                .build();

        listener.onBookingEvent(event);

        verify(paymentService).refundByBookingId(42L, "Client a annulé");
    }

    @Test
    void acceptsStringBookingIdAndUsesDefaultReason() {
        PaymentEvent event = PaymentEvent.builder()
                .eventId("evt-2")
                .eventType("BOOKING_CANCELLED")
                .data(Map.of("bookingId", "42"))
                .build();

        listener.onBookingEvent(event);

        verify(paymentService).refundByBookingId(42L, "Annulation de la réservation");
    }

    @Test
    void rejectsEventWithoutValidBookingId() {
        PaymentEvent event = PaymentEvent.builder()
                .eventId("evt-3")
                .eventType("BookingCancelled")
                .data(Map.of("reason", "Sans id"))
                .build();

        assertThatThrownBy(() -> listener.onBookingEvent(event))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(paymentService);
    }

    @Test
    void ignoresOtherEventTypes() {
        PaymentEvent event = PaymentEvent.builder()
                .eventId("evt-4")
                .eventType("BookingCreated")
                .data(Map.of("bookingId", 42L))
                .build();

        listener.onBookingEvent(event);

        verifyNoInteractions(paymentService);
    }
}