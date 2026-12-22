package com.awd.monolith.user.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Publishes committed user lifecycle events once to the RabbitMQ fanout exchange.
 */
@Component
public class UserEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(UserEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final String userEventsExchange;

    public UserEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.user-events-exchange:user.events.exchange}") String userEventsExchange
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.userEventsExchange = userEventsExchange;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onUserEvent(UserEventMessage event) {
        try {
            rabbitTemplate.convertAndSend(userEventsExchange, "", event);
            log.info("Published RabbitMQ user event: eventId={}, type={}, userId={}",
                    event.eventId(), event.eventType(), event.userId());
        } catch (AmqpException ex) {
            log.error("Failed to publish RabbitMQ user event: eventId={}, type={}, userId={}",
                    event.eventId(), event.eventType(), event.userId(), ex);
        }
    }
}
