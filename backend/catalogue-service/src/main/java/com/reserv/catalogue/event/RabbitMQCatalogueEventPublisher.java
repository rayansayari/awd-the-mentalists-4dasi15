package com.reserv.catalogue.event;

import com.reserv.catalogue.entity.Service;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Producteur RabbitMQ du Service Catalogue.
 * Publie les evenements JSON {eventId, eventType, data} vers l'exchange {@code awd.events}
 * apres le commit transactionnel (AFTER_COMMIT) afin d'eviter l'emission d'evenements en cas de rollback.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.rabbitmq.enabled", havingValue = "true", matchIfMissing = true)
public class RabbitMQCatalogueEventPublisher implements CatalogueEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final String exchange;
    private final String createdRoutingKey;
    private final String updatedRoutingKey;
    private final String desactivatedRoutingKey;
    private final String deletedRoutingKey;

    public RabbitMQCatalogueEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.exchange:awd.events}") String exchange,
            @Value("${app.rabbitmq.routing-keys.created:catalogue.service-created}") String createdRoutingKey,
            @Value("${app.rabbitmq.routing-keys.updated:catalogue.service-updated}") String updatedRoutingKey,
            @Value("${app.rabbitmq.routing-keys.desactivated:catalogue.service-desactivated}") String desactivatedRoutingKey,
            @Value("${app.rabbitmq.routing-keys.deleted:catalogue.service-deleted}") String deletedRoutingKey
    ) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
        this.createdRoutingKey = createdRoutingKey;
        this.updatedRoutingKey = updatedRoutingKey;
        this.desactivatedRoutingKey = desactivatedRoutingKey;
        this.deletedRoutingKey = deletedRoutingKey;
    }

    @Override
    public void publishServiceCreated(Service service) {
        publish("ServiceCreated", createdRoutingKey, buildServicePayload(service));
    }

    @Override
    public void publishServiceUpdated(Service service) {
        publish("ServiceUpdated", updatedRoutingKey, buildServicePayload(service));
    }

    @Override
    public void publishServiceDesactivated(Service service) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("serviceId", service.getId());
        data.put("status", service.getStatus());
        publish("ServiceDesactivated", desactivatedRoutingKey, data);
    }

    @Override
    public void publishServiceDeleted(Long serviceId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("serviceId", serviceId);
        publish("ServiceDeleted", deletedRoutingKey, data);
    }

    private Map<String, Object> buildServicePayload(Service service) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("serviceId", service.getId());
        data.put("name", service.getName());
        data.put("price", service.getPrice());
        data.put("duration", service.getDuration());
        data.put("categoryId", service.getCategoryId());
        data.put("status", service.getStatus());
        return data;
    }

    private void publish(String eventType, String routingKey, Map<String, Object> data) {
        CatalogueEvent event = CatalogueEvent.builder()
                .eventId("evt-" + UUID.randomUUID())
                .eventType(eventType)
                .data(data)
                .build();

        Runnable sendAction = () -> sendToBroker(routingKey, event);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendAction.run();
                }
            });
        } else {
            sendAction.run();
        }
    }

    private void sendToBroker(String routingKey, CatalogueEvent event) {
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, event);
            log.info("Notification envoyee a RabbitMQ : eventType={}, eventId={}, exchange={}, routingKey={}, data={}",
                    event.getEventType(), event.getEventId(), exchange, routingKey, event.getData());
        } catch (AmqpException ex) {
            log.error("Echec de publication RabbitMQ (le commit en base est conserve) : eventType={}, eventId={}, exchange={}, routingKey={}",
                    event.getEventType(), event.getEventId(), exchange, routingKey, ex);
        }
    }
}
