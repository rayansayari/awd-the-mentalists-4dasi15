package com.awd.monolith.user.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;

class RabbitMQConfigTest {

    @Test
    void configuresRabbitTemplateWithJacksonJsonMessageConverter() {
        RabbitMQConfig config = new RabbitMQConfig();
        MessageConverter converter = config.jacksonMessageConverter();
        RabbitTemplate template = config.rabbitTemplate(mock(ConnectionFactory.class), converter);

        assertThat(converter).isInstanceOf(JacksonJsonMessageConverter.class);
        assertThat(template.getMessageConverter()).isSameAs(converter);
    }
}
