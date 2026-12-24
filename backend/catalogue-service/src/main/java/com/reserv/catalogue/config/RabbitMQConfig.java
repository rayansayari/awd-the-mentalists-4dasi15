package com.reserv.catalogue.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.amqp.RabbitTemplateCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration RabbitMQ du Service Catalogue.
 * Declare l'exchange Topic {@code awd.events}, la queue durable {@code booking.catalogue-events.queue}
 * et le binding {@code catalogue.*}, ainsi que le convertisseur JSON.
 */
@Slf4j
@Configuration
@ConditionalOnProperty(name = "app.rabbitmq.enabled", havingValue = "true", matchIfMissing = true)
public class RabbitMQConfig {

    public static final String DEFAULT_EXCHANGE = "awd.events";
    public static final String DEFAULT_BOOKING_QUEUE = "booking.catalogue-events.queue";
    public static final String DEFAULT_ROUTING_PATTERN = "catalogue.*";

    @Value("${app.rabbitmq.exchange:" + DEFAULT_EXCHANGE + "}")
    private String exchangeName;

    @Value("${app.rabbitmq.booking-queue:" + DEFAULT_BOOKING_QUEUE + "}")
    private String bookingQueueName;

    @Value("${app.rabbitmq.routing-key-pattern:" + DEFAULT_ROUTING_PATTERN + "}")
    private String routingKeyPattern;

    @Bean
    public TopicExchange catalogueEventsExchange() {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public Queue bookingCatalogueEventsQueue() {
        return QueueBuilder.durable(bookingQueueName).build();
    }

    @Bean
    public Binding bookingCatalogueEventsBinding(Queue bookingCatalogueEventsQueue, TopicExchange catalogueEventsExchange) {
        return BindingBuilder.bind(bookingCatalogueEventsQueue)
                .to(catalogueEventsExchange)
                .with(routingKeyPattern);
    }

    @Bean
    public MessageConverter jacksonMessageConverter() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return new Jackson2JsonMessageConverter(mapper);
    }

    @Bean
    public RabbitTemplateCustomizer catalogueRabbitTemplateCustomizer(MessageConverter jacksonMessageConverter) {
        return rabbitTemplate -> {
            rabbitTemplate.setMessageConverter(jacksonMessageConverter);
            rabbitTemplate.setReturnsCallback(returned -> log.error(
                    "Message RabbitMQ non route : exchange={}, routingKey={}, replyCode={}, replyText={}",
                    returned.getExchange(), returned.getRoutingKey(),
                    returned.getReplyCode(), returned.getReplyText()));
        };
    }
}
