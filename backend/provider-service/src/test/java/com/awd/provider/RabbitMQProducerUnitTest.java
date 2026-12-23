package com.awd.provider;

import com.awd.provider.config.RabbitMQConfig;
import com.awd.provider.event.ProviderCreatedEvent;
import com.awd.provider.event.ProviderDeletedEvent;
import com.awd.provider.event.ProviderEventData;
import com.awd.provider.event.ProviderEventPublisher;
import com.awd.provider.event.ProviderUpdatedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.MessageConverter;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class RabbitMQProducerUnitTest {

    @Test
    void jsonMessageConverter_serializesProviderUpdatedEventWithExpectedStructure() {
        RabbitMQConfig config = new RabbitMQConfig();
        MessageConverter converter = config.jacksonMessageConverter();

        ProviderEventData data = new ProviderEventData(
                25L, "Example Provider", "Plombier", 5,
                List.of(1L, 2L, 3L), List.of("Plomberie", "Chauffage", "Sanitaire"),
                "Tunis", List.of("Tunis"), "ACTIVE"
        );
        ProviderUpdatedEvent event = ProviderUpdatedEvent.of(15L, data);

        Message message = converter.toMessage(event, new MessageProperties());
        String json = new String(message.getBody(), StandardCharsets.UTF_8);

        assertThat(json).contains("\"eventType\":\"PROVIDER_UPDATED\"");
        assertThat(json).contains("\"providerId\":15");
        assertThat(json).contains("\"userId\":25");
        assertThat(json).contains("\"professionalName\":\"Example Provider\"");
        assertThat(json).contains("\"skills\":[1,2,3]");
        assertThat(json).contains("\"serviceZone\":\"Tunis\"");
        assertThat(json).contains("\"status\":\"ACTIVE\"");
        assertThat(json).contains("\"timestamp\":");
    }

    @Test
    void eventPublisher_publishesToExpectedRoutingKeysAndHandlesBrokerErrorsGracefully() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        ProviderEventPublisher publisher = new ProviderEventPublisher(
                rabbitTemplate,
                "servicehub.provider.exchange",
                "provider.created",
                "provider.updated",
                "provider.deleted"
        );

        ProviderEventData data = new ProviderEventData(
                10L, "Test Pro", null, null, List.of(), List.of(), null, List.of(), "PENDING");

        ProviderCreatedEvent created = ProviderCreatedEvent.of(1L, data);
        ProviderUpdatedEvent updated = ProviderUpdatedEvent.of(1L, data);
        ProviderDeletedEvent deleted = ProviderDeletedEvent.of(1L, data);

        publisher.onProviderEvent(created);
        publisher.onProviderEvent(updated);
        publisher.onProviderEvent(deleted);

        verify(rabbitTemplate).convertAndSend(eq("servicehub.provider.exchange"), eq("provider.created"), eq(created), any(CorrelationData.class));
        verify(rabbitTemplate).convertAndSend(eq("servicehub.provider.exchange"), eq("provider.updated"), eq(updated), any(CorrelationData.class));
        verify(rabbitTemplate).convertAndSend(eq("servicehub.provider.exchange"), eq("provider.deleted"), eq(deleted), any(CorrelationData.class));

        doThrow(new AmqpException("Broker unavailable"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class), any(CorrelationData.class));

        assertThatNoException().isThrownBy(() -> publisher.onProviderEvent(updated));

        doThrow(new IllegalStateException("Unexpected serialization failure"))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class), any(CorrelationData.class));

        assertThatNoException().isThrownBy(() -> publisher.onProviderEvent(updated));
        assertThatNoException().isThrownBy(() -> publisher.onProviderEvent(null));
    }
}
