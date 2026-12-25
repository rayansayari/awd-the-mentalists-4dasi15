package com.reserv.review.event;

import com.reserv.review.config.RabbitConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Publie review.rating-updated sur l'exchange awd.events, une fois la nouvelle moyenne validée en base.
 * Si RabbitMQ est indisponible, l'erreur est journalisée sans faire échouer la requête REST.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReviewEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRatingUpdated(RatingUpdatedEvent event) {
        RatingUpdatedEvent.Data data = event.getData();
        try {
            rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.RATING_UPDATED_KEY, event);
            log.info("Événement publié [routingKey={}, eventId={}, providerId={}, averageRating={}, ratingCount={}]",
                    RabbitConfig.RATING_UPDATED_KEY, event.getEventId(),
                    data.getProviderId(), data.getAverageRating(), data.getRatingCount());
        } catch (AmqpException ex) {
            log.error("Échec de publication [routingKey={}, eventId={}, providerId={}, averageRating={}, ratingCount={}]",
                    RabbitConfig.RATING_UPDATED_KEY, event.getEventId(),
                    data.getProviderId(), data.getAverageRating(), data.getRatingCount(), ex);
        }
    }
}
