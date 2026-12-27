package com.awd.monolith.notification.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Queues consumed by the notification-service.
 * Booking and Payment publish on the {@code awd.events} topic exchange,
 * the User Service on its own {@code user.events.exchange} fanout exchange.
 * A message still failing after all retries goes to the dead letter queue.
 */
@Configuration
public class RabbitMQConfig {

    @Bean
    public TopicExchange awdEventsExchange(@Value("${app.rabbitmq.exchange}") String name) {
        return new TopicExchange(name, true, false);
    }

    @Bean
    public FanoutExchange userEventsExchange(@Value("${app.rabbitmq.user-events-exchange}") String name) {
        return new FanoutExchange(name, true, false);
    }

    @Bean
    public Queue notificationEventsQueue(
            @Value("${app.rabbitmq.events-queue}") String name,
            @Value("${app.rabbitmq.dead-letter-queue}") String deadLetterQueue
    ) {
        return QueueBuilder.durable(name).deadLetterExchange("").deadLetterRoutingKey(deadLetterQueue).build();
    }

    @Bean
    public Queue notificationUserEventsQueue(
            @Value("${app.rabbitmq.user-events-queue}") String name,
            @Value("${app.rabbitmq.dead-letter-queue}") String deadLetterQueue
    ) {
        return QueueBuilder.durable(name).deadLetterExchange("").deadLetterRoutingKey(deadLetterQueue).build();
    }

    @Bean
    public Queue notificationDeadLetterQueue(@Value("${app.rabbitmq.dead-letter-queue}") String name) {
        return QueueBuilder.durable(name).build();
    }

    @Bean
    public Binding bookingEventsBinding(Queue notificationEventsQueue, TopicExchange awdEventsExchange) {
        return BindingBuilder.bind(notificationEventsQueue).to(awdEventsExchange).with("booking.*");
    }

    @Bean
    public Binding paymentEventsBinding(Queue notificationEventsQueue, TopicExchange awdEventsExchange) {
        return BindingBuilder.bind(notificationEventsQueue).to(awdEventsExchange).with("payment.*");
    }

    @Bean
    public Binding userEventsBinding(Queue notificationUserEventsQueue, FanoutExchange userEventsExchange) {
        return BindingBuilder.bind(notificationUserEventsQueue).to(userEventsExchange);
    }

    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
