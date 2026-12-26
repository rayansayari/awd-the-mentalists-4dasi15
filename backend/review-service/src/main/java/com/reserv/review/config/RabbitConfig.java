package com.reserv.review.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration RabbitMQ du Review Service : exchange partagé awd.events, file dédiée à
 * booking.completed (avec sa file d'erreur) et convertisseur JSON.
 * La file de review.rating-updated appartient au Provider Service : elle n'est pas déclarée ici.
 */
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "awd.events";
    public static final String BOOKING_COMPLETED_KEY = "booking.completed";
    public static final String BOOKING_COMPLETED_QUEUE = "review.booking-completed.queue";
    public static final String BOOKING_COMPLETED_DLQ = "review.booking-completed.dlq";
    public static final String RATING_UPDATED_KEY = "review.rating-updated";
    public static final String TRACE_QUEUE = "review.events.trace";
    private static final int TRACE_MAX_MESSAGES = 100;

    @Bean
    public TopicExchange awdEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    /**
     * Un message rejeté est transféré vers la file d'erreur via l'exchange par défaut ("").
     */
    @Bean
    public Queue bookingCompletedQueue() {
        return QueueBuilder.durable(BOOKING_COMPLETED_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(BOOKING_COMPLETED_DLQ)
                .build();
    }

    @Bean
    public Queue bookingCompletedDeadLetterQueue() {
        return QueueBuilder.durable(BOOKING_COMPLETED_DLQ).build();
    }

    @Bean
    public Binding bookingCompletedBinding(Queue bookingCompletedQueue, TopicExchange awdEventsExchange) {
        return BindingBuilder.bind(bookingCompletedQueue).to(awdEventsExchange).with(BOOKING_COMPLETED_KEY);
    }

    /**
     * File de suivi : copie des événements reçus et publiés, à lire avec « Get messages » dans l'interface RabbitMQ.
     * Aucun service ne la consomme ; seuls les derniers messages sont conservés.
     */
    @Bean
    @ConditionalOnProperty(name = "review.events.trace-enabled", havingValue = "true")
    public Declarables eventTrace(TopicExchange awdEventsExchange) {
        Queue traceQueue = QueueBuilder.durable(TRACE_QUEUE).maxLength(TRACE_MAX_MESSAGES).build();
        return new Declarables(
                traceQueue,
                BindingBuilder.bind(traceQueue).to(awdEventsExchange).with(BOOKING_COMPLETED_KEY),
                BindingBuilder.bind(traceQueue).to(awdEventsExchange).with(RATING_UPDATED_KEY));
    }

    /**
     * À la réception, le type cible est déduit du paramètre du listener (et non de l'en-tête __TypeId__),
     * car la classe d'événement du Booking Service n'existe pas dans ce microservice.
     */
    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
