package com.awd.provider.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Producteur RabbitMQ transactionnel : publie les evenements uniquement apres
 * le commit MySQL (AFTER_COMMIT), garantissant qu'aucun evenement n'est emis
 * en cas d'echec ou de rollback.
 */
@Slf4j
@Component
public class ProviderEventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final String providerExchange;
    private final String createdRoutingKey;
    private final String updatedRoutingKey;
    private final String deletedRoutingKey;

    public ProviderEventPublisher(
            RabbitTemplate rabbitTemplate,
            @Value("${app.rabbitmq.provider-exchange:servicehub.provider.exchange}") String providerExchange,
            @Value("${app.rabbitmq.routing-keys.created:provider.created}") String createdRoutingKey,
            @Value("${app.rabbitmq.routing-keys.updated:provider.updated}") String updatedRoutingKey,
            @Value("${app.rabbitmq.routing-keys.deleted:provider.deleted}") String deletedRoutingKey) {
        this.rabbitTemplate = rabbitTemplate;
        this.providerExchange = providerExchange;
        this.createdRoutingKey = createdRoutingKey;
        this.updatedRoutingKey = updatedRoutingKey;
        this.deletedRoutingKey = deletedRoutingKey;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onProviderEvent(ProviderEvent event) {
        if (event == null || event.eventType() == null) {
            log.warn("Evenement Provider ignore car null ou sans eventType : {}", event);
            return;
        }
        String routingKey = resolveRoutingKey(event.eventType());
        CorrelationData correlationData = new CorrelationData(event.eventId());
        try {
            rabbitTemplate.convertAndSend(providerExchange, routingKey, event, correlationData);
            log.info("Evenement RabbitMQ publie : eventId={}, eventType={}, providerId={}, exchange={}, routingKey={}",
                    event.eventId(), event.eventType(), event.providerId(), providerExchange, routingKey);
        } catch (AmqpException ex) {
            log.error("Echec de publication RabbitMQ (apres tentatives) : eventId={}, eventType={}, providerId={}, exchange={}, routingKey={}. "
                    + "Le commit MySQL est conserve ; un rattrapage peut etre necessaire.",
                    event.eventId(), event.eventType(), event.providerId(), providerExchange, routingKey, ex);
        } catch (RuntimeException ex) {
            log.error("Erreur inattendue lors de la publication RabbitMQ : eventId={}, eventType={}, providerId={}, exchange={}, routingKey={}",
                    event.eventId(), event.eventType(), event.providerId(), providerExchange, routingKey, ex);
        }
    }

    String resolveRoutingKey(ProviderEventType eventType) {
        return switch (eventType) {
            case PROVIDER_CREATED -> createdRoutingKey;
            case PROVIDER_UPDATED -> updatedRoutingKey;
            case PROVIDER_DELETED -> deletedRoutingKey;
        };
    }
}
