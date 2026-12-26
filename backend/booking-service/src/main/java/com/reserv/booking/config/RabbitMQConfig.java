package com.reserv.booking.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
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
 * Configuration RabbitMQ du Booking Service :
 * déclare l'exchange commun {@code awd.events}, la file des résultats de paiement,
 * sa Dead Letter Queue et la sérialisation JSON.
 */
@Configuration
public class RabbitMQConfig {

    @Value("${app.rabbitmq.exchange:awd.events}")
    private String exchangeName;

    @Value("${app.rabbitmq.dlx:booking.dlx}")
    private String dlxName;

    @Value("${app.rabbitmq.payment-queue:booking.payment.queue}")
    private String paymentQueueName;

    @Value("${app.rabbitmq.payment-dlq:booking.payment.dlq}")
    private String paymentDlqName;

    @Value("${app.rabbitmq.routing-keys.payment-succeeded:payment.succeeded}")
    private String paymentSucceededRoutingKey;

    @Value("${app.rabbitmq.routing-keys.payment-failed:payment.failed}")
    private String paymentFailedRoutingKey;

    @Bean
    public TopicExchange awdEventsExchange() {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public DirectExchange bookingDlx() {
        return new DirectExchange(dlxName, true, false);
    }

    @Bean
    public Queue bookingPaymentQueue() {
        return QueueBuilder.durable(paymentQueueName)
                .withArgument("x-dead-letter-exchange", dlxName)
                .withArgument("x-dead-letter-routing-key", paymentDlqName)
                .build();
    }

    @Bean
    public Queue bookingPaymentDlq() {
        return QueueBuilder.durable(paymentDlqName).build();
    }

    @Bean
    public Binding paymentSucceededBinding(Queue bookingPaymentQueue, TopicExchange awdEventsExchange) {
        return BindingBuilder.bind(bookingPaymentQueue)
                .to(awdEventsExchange)
                .with(paymentSucceededRoutingKey);
    }

    @Bean
    public Binding paymentFailedBinding(Queue bookingPaymentQueue, TopicExchange awdEventsExchange) {
        return BindingBuilder.bind(bookingPaymentQueue)
                .to(awdEventsExchange)
                .with(paymentFailedRoutingKey);
    }

    @Bean
    public Binding paymentDlqBinding(Queue bookingPaymentDlq, DirectExchange bookingDlx) {
        return BindingBuilder.bind(bookingPaymentDlq)
                .to(bookingDlx)
                .with(paymentDlqName);
    }

    @Bean
    public MessageConverter jacksonMessageConverter() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return new Jackson2JsonMessageConverter(mapper);
    }

    @Bean
    public RabbitTemplateCustomizer bookingRabbitTemplateCustomizer(MessageConverter jacksonMessageConverter) {
        return rabbitTemplate -> rabbitTemplate.setMessageConverter(jacksonMessageConverter);
    }
}
