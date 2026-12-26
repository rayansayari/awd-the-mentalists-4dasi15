package com.reserv.booking.event;

import com.reserv.booking.entity.Booking;
import com.reserv.booking.entity.BookingStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RabbitBookingEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    private RabbitBookingEventPublisher publisher;
    private Booking sampleBooking;

    @BeforeEach
    void setUp() {
        publisher = new RabbitBookingEventPublisher(
                rabbitTemplate,
                "awd.events",
                "booking.created",
                "booking.confirmed",
                "booking.cancelled",
                "booking.completed"
        );
        sampleBooking = Booking.builder()
                .id(42L)
                .clientId(7L)
                .providerId(15L)
                .serviceId(3L)
                .bookingDate(LocalDate.now().plusDays(2))
                .startTime(LocalTime.of(10, 0))
                .endTime(LocalTime.of(10, 45))
                .totalPrice(new BigDecimal("25.000"))
                .status(BookingStatus.PENDING)
                .build();
    }

    @Test
    @DisplayName("Publie BookingCreated sur awd.events avec la clé booking.created")
    void publishesBookingCreatedEvent() {
        publisher.publishBookingCreated(sampleBooking);

        ArgumentCaptor<BookingEvent> captor = ArgumentCaptor.forClass(BookingEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("awd.events"), eq("booking.created"), captor.capture());

        BookingEvent event = captor.getValue();
        assertNotNull(event.getEventId());
        assertEquals("BookingCreated", event.getEventType());
        assertEquals(42L, event.getData().get("bookingId"));
    }

    @Test
    @DisplayName("Publie BookingCompleted sur awd.events avec la clé booking.completed")
    void publishesBookingCompletedEvent() {
        sampleBooking.setStatus(BookingStatus.COMPLETED);
        publisher.publishBookingCompleted(sampleBooking);

        ArgumentCaptor<BookingEvent> captor = ArgumentCaptor.forClass(BookingEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("awd.events"), eq("booking.completed"), captor.capture());

        BookingEvent event = captor.getValue();
        assertEquals("BookingCompleted", event.getEventType());
        assertEquals(BookingStatus.COMPLETED, event.getData().get("status"));
    }

    @Test
    @DisplayName("Ne bloque pas l'exécution si RabbitMQ est indisponible")
    void handlesBrokerFailureGracefully() {
        doThrow(new AmqpException("Broker injoignable"))
                .when(rabbitTemplate).convertAndSend(eq("awd.events"), eq("booking.created"), any(BookingEvent.class));

        assertDoesNotThrow(() -> publisher.publishBookingCreated(sampleBooking));
    }
}
