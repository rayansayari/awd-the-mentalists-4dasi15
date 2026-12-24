package com.reserv.catalogue.event;

import com.reserv.catalogue.entity.Service;
import com.reserv.catalogue.entity.ServiceStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RabbitMQCatalogueEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    private RabbitMQCatalogueEventPublisher publisher;
    private Service service;

    @BeforeEach
    void setUp() {
        publisher = new RabbitMQCatalogueEventPublisher(
                rabbitTemplate,
                "awd.events",
                "catalogue.service-created",
                "catalogue.service-updated",
                "catalogue.service-desactivated",
                "catalogue.service-deleted"
        );

        service = Service.builder()
                .id(3L)
                .name("Coupe de cheveux")
                .price(new BigDecimal("25.000"))
                .duration(45)
                .categoryId(2L)
                .status(ServiceStatus.Available)
                .build();
    }

    @Test
    @DisplayName("ServiceCreated est publie vers awd.events avec la cle catalogue.service-created")
    void publishServiceCreated() {
        publisher.publishServiceCreated(service);

        ArgumentCaptor<CatalogueEvent> captor = ArgumentCaptor.forClass(CatalogueEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("awd.events"), eq("catalogue.service-created"), captor.capture());

        CatalogueEvent event = captor.getValue();
        assertNotNull(event.getEventId());
        assertTrue(event.getEventId().startsWith("evt-"));
        assertEquals("ServiceCreated", event.getEventType());
        assertEquals(3L, event.getData().get("serviceId"));
        assertEquals("Coupe de cheveux", event.getData().get("name"));
        assertEquals(new BigDecimal("25.000"), event.getData().get("price"));
        assertEquals(45, event.getData().get("duration"));
        assertEquals(2L, event.getData().get("categoryId"));
        assertEquals(ServiceStatus.Available, event.getData().get("status"));
    }

    @Test
    @DisplayName("ServiceUpdated est publie vers awd.events avec la cle catalogue.service-updated")
    void publishServiceUpdated() {
        service.setPrice(new BigDecimal("30.000"));
        publisher.publishServiceUpdated(service);

        ArgumentCaptor<CatalogueEvent> captor = ArgumentCaptor.forClass(CatalogueEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("awd.events"), eq("catalogue.service-updated"), captor.capture());

        CatalogueEvent event = captor.getValue();
        assertEquals("ServiceUpdated", event.getEventType());
        assertEquals(new BigDecimal("30.000"), event.getData().get("price"));
    }

    @Test
    @DisplayName("ServiceDesactivated est publie vers awd.events avec serviceId et status Inavailable")
    void publishServiceDesactivated() {
        service.setStatus(ServiceStatus.Inavailable);
        publisher.publishServiceDesactivated(service);

        ArgumentCaptor<CatalogueEvent> captor = ArgumentCaptor.forClass(CatalogueEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("awd.events"), eq("catalogue.service-desactivated"), captor.capture());

        CatalogueEvent event = captor.getValue();
        assertEquals("ServiceDesactivated", event.getEventType());
        assertEquals(3L, event.getData().get("serviceId"));
        assertEquals(ServiceStatus.Inavailable, event.getData().get("status"));
        assertEquals(2, event.getData().size());
    }

    @Test
    @DisplayName("ServiceDeleted est publie vers awd.events avec uniquement serviceId")
    void publishServiceDeleted() {
        publisher.publishServiceDeleted(3L);

        ArgumentCaptor<CatalogueEvent> captor = ArgumentCaptor.forClass(CatalogueEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("awd.events"), eq("catalogue.service-deleted"), captor.capture());

        CatalogueEvent event = captor.getValue();
        assertEquals("ServiceDeleted", event.getEventType());
        assertEquals(3L, event.getData().get("serviceId"));
        assertEquals(1, event.getData().size());
    }

    @Test
    @DisplayName("Une erreur AMQP est interceptee sans casser la requete metier")
    void handlesAmqpFailureGracefully() {
        doThrow(new AmqpException("Broker unreachable"))
                .when(rabbitTemplate)
                .convertAndSend(any(String.class), any(String.class), any(CatalogueEvent.class));

        assertDoesNotThrow(() -> publisher.publishServiceCreated(service));
    }
}
