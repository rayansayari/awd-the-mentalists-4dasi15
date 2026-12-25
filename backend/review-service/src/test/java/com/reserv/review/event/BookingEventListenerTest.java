package com.reserv.review.event;

import com.reserv.review.service.ReviewService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class BookingEventListenerTest {

    @Mock
    private ReviewService reviewService;

    @InjectMocks
    private BookingEventListener listener;

    private BookingCompletedEvent event;

    @BeforeEach
    void setUp() {
        event = BookingCompletedEvent.builder()
                .eventId("evt-1")
                .eventType("BookingCompleted")
                .data(BookingCompletedEvent.Data.builder()
                        .bookingId(42L).clientId(7L).providerId(15L).status("COMPLETED")
                        .build())
                .build();
    }

    @Test
    @DisplayName("Un événement valide enregistre la réservation comme évaluable")
    void validEvent_registersBooking() {
        listener.onBookingCompleted(event);

        verify(reviewService).registerCompletedBooking(42L, 7L, 15L);
    }

    @Test
    @DisplayName("Un événement sans données est rejeté (file d'erreur)")
    void missingData_rejected() {
        event.setData(null);

        assertRejected();
    }

    @Test
    @DisplayName("Un événement sans clientId est rejeté (file d'erreur)")
    void missingClientId_rejected() {
        event.getData().setClientId(null);

        assertRejected();
    }

    @Test
    @DisplayName("Un événement d'un autre type est rejeté (file d'erreur)")
    void unexpectedType_rejected() {
        event.setEventType("BookingCancelled");

        assertRejected();
    }

    @Test
    @DisplayName("Un événement dont le statut n'est pas COMPLETED est rejeté (file d'erreur)")
    void unexpectedStatus_rejected() {
        event.getData().setStatus("CONFIRMED");

        assertRejected();
    }

    private void assertRejected() {
        assertThrows(IllegalArgumentException.class, () -> listener.onBookingCompleted(event));
        verifyNoInteractions(reviewService);
    }
}
