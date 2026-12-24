package com.reserv.booking.event;

import com.reserv.booking.entity.Booking;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Producteur RabbitMQ publiant les événements du cycle de vie d'une réservation sur l'exchange {@code awd.events}.
 * La publication est différée après le commit JPA lorsqu'une transaction est active, et reste tolérante aux pannes du broker.
 */
@Slf4j
@Primary
@Component
@ConditionalOnProperty(name = "app.rabbitmq.enabled", havingValue = "true", matchIfMissing = true)
public class RabbitBookingEventPublisher implements BookingEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final String exchangeName;
    private final String bookingCreatedRoutingKey;
    private final String bookingConfirmedRoutingKey;
    private final String bookingCancelledRoutingKey;
    private final String bookingCompletedRoutingKey;

    public RabbitBookingEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.exchange:awd.events}") String exchangeName,
            @Value("${app.rabbitmq.routing-keys.booking-created:booking.created}") String bookingCreatedRoutingKey,
            @Value("${app.rabbitmq.routing-keys.booking-confirmed:booking.confirmed}") String bookingConfirmedRoutingKey,
            @Value("${app.rabbitmq.routing-keys.booking-cancelled:booking.cancelled}") String bookingCancelledRoutingKey,
            @Value("${app.rabbitmq.routing-keys.booking-completed:booking.completed}") String bookingCompletedRoutingKey
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchangeName = exchangeName;
        this.bookingCreatedRoutingKey = bookingCreatedRoutingKey;
        this.bookingConfirmedRoutingKey = bookingConfirmedRoutingKey;
        this.bookingCancelledRoutingKey = bookingCancelledRoutingKey;
        this.bookingCompletedRoutingKey = bookingCompletedRoutingKey;
    }

    @Override
    public void publishBookingCreated(Booking booking) {
        publishAfterCommitOrNow(bookingCreatedRoutingKey, BookingEventFactory.bookingCreated(booking));
    }

    @Override
    public void publishBookingConfirmed(Booking booking) {
        publishAfterCommitOrNow(bookingConfirmedRoutingKey, BookingEventFactory.bookingConfirmed(booking));
    }

    @Override
    public void publishBookingCancelled(Booking booking, String reason) {
        publishAfterCommitOrNow(bookingCancelledRoutingKey, BookingEventFactory.bookingCancelled(booking, reason));
    }

    @Override
    public void publishBookingCompleted(Booking booking) {
        publishAfterCommitOrNow(bookingCompletedRoutingKey, BookingEventFactory.bookingCompleted(booking));
    }

    private void publishAfterCommitOrNow(String routingKey, BookingEvent event) {
        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendToBroker(routingKey, event);
                }
            });
            return;
        }
        sendToBroker(routingKey, event);
    }

    private void sendToBroker(String routingKey, BookingEvent event) {
        try {
            rabbitTemplate.convertAndSend(exchangeName, routingKey, event);
            log.info("Événement RabbitMQ publié : exchange={}, routingKey={}, eventType={}, eventId={}",
                    exchangeName, routingKey, event.getEventType(), event.getEventId());
        } catch (AmqpException ex) {
            log.error("Échec de publication RabbitMQ (la base locale reste cohérente) : exchange={}, routingKey={}, eventType={}, erreur={}",
                    exchangeName, routingKey, event.getEventType(), ex.getMessage());
        } catch (RuntimeException ex) {
            log.error("Erreur inattendue lors de la publication RabbitMQ : routingKey={}, eventType={}, erreur={}",
                    routingKey, event.getEventType(), ex.getMessage());
        }
    }
}
