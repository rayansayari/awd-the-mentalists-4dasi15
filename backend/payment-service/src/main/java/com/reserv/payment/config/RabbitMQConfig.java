package com.reserv.payment.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.amqp.RabbitTemplateCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Value("${app.rabbitmq.exchange:awd.events}")
    private String exchangeName;

    @Value("${app.rabbitmq.booking-events-queue:payment.booking-events.queue}")
    private String bookingQueueName;

    @Value("${app.rabbitmq.booking-events-dlq:payment.booking-events.dlq}")
    private String bookingDlqName;

    @Value("${app.rabbitmq.routing-keys.booking-cancelled:booking.cancelled}")
    private String bookingCancelledRoutingKey;

    @Bean
    public TopicExchange awdEventsExchange() {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public Queue paymentBookingEventsQueue() {
        return QueueBuilder.durable(bookingQueueName)
                .deadLetterExchange("")
                .deadLetterRoutingKey(bookingDlqName)
                .build();
    }

    @Bean
    public Queue paymentBookingEventsDlq() {
        return QueueBuilder.durable(bookingDlqName).build();
    }

    @Bean
    public Binding bookingCancelledBinding(Queue paymentBookingEventsQueue, TopicExchange awdEventsExchange) {
        return BindingBuilder.bind(paymentBookingEventsQueue)
                .to(awdEventsExchange)
                .with(bookingCancelledRoutingKey);
    }

    @Bean
    public MessageConverter jacksonMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        // Déduit le type cible depuis le listener plutôt que de __TypeId__
        typeMapper.setTypePrecedence(Jackson2JavaTypeMapper.TypePrecedence.INFERRED);
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }

    @Bean
    public RabbitTemplateCustomizer paymentRabbitTemplateCustomizer(MessageConverter jacksonMessageConverter) {
        return rabbitTemplate -> rabbitTemplate.setMessageConverter(jacksonMessageConverter);
    }
}