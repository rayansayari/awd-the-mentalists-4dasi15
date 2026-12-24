package com.reserv.booking.event;

import com.reserv.booking.entity.Booking;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Implémentation de repli journalisant les événements lorsque RabbitMQ est désactivé ({@code app.rabbitmq.enabled=false}).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.rabbitmq.enabled", havingValue = "false")
public class LoggingBookingEventPublisher implements BookingEventPublisher {

    @Override
    public void publishBookingCreated(Booking booking) {
        logEvent(BookingEventFactory.bookingCreated(booking));
    }

    @Override
    public void publishBookingConfirmed(Booking booking) {
        logEvent(BookingEventFactory.bookingConfirmed(booking));
    }

    @Override
    public void publishBookingCancelled(Booking booking, String reason) {
        logEvent(BookingEventFactory.bookingCancelled(booking, reason));
    }

    @Override
    public void publishBookingCompleted(Booking booking) {
        logEvent(BookingEventFactory.bookingCompleted(booking));
    }

    private void logEvent(BookingEvent event) {
        log.info("Événement simulé (RabbitMQ désactivé) [eventType={}, eventId={}, data={}]",
                event.getEventType(), event.getEventId(), event.getData());
    }
}
