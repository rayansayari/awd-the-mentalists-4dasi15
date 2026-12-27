package com.awd.monolith.notification.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * RabbitMQ consumer. An exception triggers the configured retries, then the dead letter queue.
 */
@Component
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);

    private final EventNotificationHandler handler;

    public NotificationEventListener(EventNotificationHandler handler) {
        this.handler = handler;
    }

    @RabbitListener(queues = "${app.rabbitmq.events-queue}")
    public void onDomainEvent(DomainEvent event) {
        log.info("Event received: type={}, eventId={}", event.eventType(), event.eventId());
        handler.handle(event);
    }

    @RabbitListener(queues = "${app.rabbitmq.user-events-queue}")
    public void onUserEvent(UserEvent event) {
        log.info("User event received: type={}, eventId={}", event.eventType(), event.eventId());
        handler.handle(event);
    }
}
