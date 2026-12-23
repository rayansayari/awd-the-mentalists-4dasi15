package com.awd.provider.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.amqp.RabbitTemplateCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration RabbitMQ pour le Provider Service (producteur d'evenements JSON).
 * Declare le TopicExchange, les files Booking/Review, les bindings et les Dead Letter Queues.
 */
@Slf4j
@Configuration
public class RabbitMQConfig {

    @Value("${app.rabbitmq.provider-exchange:servicehub.provider.exchange}")
    private String providerExchangeName;

    @Value("${app.rabbitmq.provider-dlx:servicehub.provider.dlx}")
    private String providerDlxName;

    @Value("${app.rabbitmq.booking-queue:booking.provider.queue}")
    private String bookingQueueName;

    @Value("${app.rabbitmq.review-queue:review.provider.queue}")
    private String reviewQueueName;

    @Value("${app.rabbitmq.booking-dlq:booking.provider.dlq}")
    private String bookingDlqName;

    @Value("${app.rabbitmq.review-dlq:review.provider.dlq}")
    private String reviewDlqName;

    @Bean
    public TopicExchange providerExchange() {
        return new TopicExchange(providerExchangeName, true, false);
    }

    @Bean
    public DirectExchange providerDlx() {
        return new DirectExchange(providerDlxName, true, false);
    }

    @Bean
    public Queue bookingProviderQueue() {
        return QueueBuilder.durable(bookingQueueName)
                .withArgument("x-dead-letter-exchange", providerDlxName)
                .withArgument("x-dead-letter-routing-key", bookingDlqName)
                .build();
    }

    @Bean
    public Queue reviewProviderQueue() {
        return QueueBuilder.durable(reviewQueueName)
                .withArgument("x-dead-letter-exchange", providerDlxName)
                .withArgument("x-dead-letter-routing-key", reviewDlqName)
                .build();
    }

    @Bean
    public Queue bookingProviderDlq() {
        return QueueBuilder.durable(bookingDlqName).build();
    }

    @Bean
    public Queue reviewProviderDlq() {
        return QueueBuilder.durable(reviewDlqName).build();
    }

    @Bean
    public Binding bookingProviderBinding(Queue bookingProviderQueue, TopicExchange providerExchange) {
        return BindingBuilder.bind(bookingProviderQueue).to(providerExchange).with("provider.*");
    }

    @Bean
    public Binding reviewProviderBinding(Queue reviewProviderQueue, TopicExchange providerExchange) {
        return BindingBuilder.bind(reviewProviderQueue).to(providerExchange).with("provider.*");
    }

    @Bean
    public Binding bookingDlqBinding(Queue bookingProviderDlq, DirectExchange providerDlx) {
        return BindingBuilder.bind(bookingProviderDlq).to(providerDlx).with(bookingDlqName);
    }

    @Bean
    public Binding reviewDlqBinding(Queue reviewProviderDlq, DirectExchange providerDlx) {
        return BindingBuilder.bind(reviewProviderDlq).to(providerDlx).with(reviewDlqName);
    }

    @Bean
    public MessageConverter jacksonMessageConverter() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return new Jackson2JsonMessageConverter(mapper);
    }

    @Bean
    public RabbitTemplateCustomizer providerRabbitTemplateCustomizer(MessageConverter jacksonMessageConverter) {
        return rabbitTemplate -> {
            rabbitTemplate.setMessageConverter(jacksonMessageConverter);
            rabbitTemplate.setMandatory(true);
            rabbitTemplate.setConfirmCallback((correlationData, ack, cause) -> {
                String id = correlationData != null ? correlationData.getId() : "unknown";
                if (ack) {
                    log.info("RabbitMQ ACK confirme pour eventId={}", id);
                } else {
                    log.error("RabbitMQ NACK recu pour eventId={}, cause={}, returned={}",
                            id, cause, correlationData != null ? correlationData.getReturned() : null);
                }
            });
            rabbitTemplate.setReturnsCallback(returned -> log.error(
                    "Message RabbitMQ non route : exchange={}, routingKey={}, replyCode={}, replyText={}",
                    returned.getExchange(), returned.getRoutingKey(),
                    returned.getReplyCode(), returned.getReplyText()));
        };
    }
}
