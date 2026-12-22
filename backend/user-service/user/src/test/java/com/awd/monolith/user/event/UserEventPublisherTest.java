package com.awd.monolith.user.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.awd.monolith.user.entity.Role;
import com.awd.monolith.user.entity.User;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class UserEventPublisherTest {

    @Test
    void publishesUserEventOnceToFanoutExchange() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        UserEventPublisher publisher = new UserEventPublisher(rabbitTemplate, "user.events.exchange");

        User user = new User("Alice", "Smith", "alice@example.com", "hashed", Role.CLIENT, null);
        user.setId(10L);
        UserEventMessage message = UserEventMessage.of(UserEventType.USER_CREATED, user);

        publisher.onUserEvent(message);

        ArgumentCaptor<UserEventMessage> captor = ArgumentCaptor.forClass(UserEventMessage.class);
        verify(rabbitTemplate).convertAndSend(
                org.mockito.ArgumentMatchers.eq("user.events.exchange"),
                org.mockito.ArgumentMatchers.eq(""),
                captor.capture()
        );

        UserEventMessage sent = captor.getValue();
        assertThat(sent.eventType()).isEqualTo(UserEventType.USER_CREATED);
        assertThat(sent.userId()).isEqualTo(10L);
        assertThat(sent.email()).isEqualTo("alice@example.com");
        assertThat(sent.role()).isEqualTo(Role.CLIENT);
        assertThat(sent.eventId()).isNotBlank();
        assertThat(sent.occurredAt()).isNotNull();
    }
}
