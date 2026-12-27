package com.awd.monolith.notification;

import com.awd.monolith.notification.client.ProviderClient;
import com.awd.monolith.notification.event.DomainEvent;
import com.awd.monolith.notification.event.NotificationEventListener;
import com.awd.monolith.notification.repository.NotificationLogRepository;
import com.awd.monolith.notification.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class EventNotificationIntegrationTest {

    private static final DomainEvent CONFIRMED = new DomainEvent("evt-100", "BookingConfirmed", Map.of(
            "bookingId", 42, "clientId", 7, "providerId", 3, "bookingDate", "2026-12-28", "startTime", "10:00:00"));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationEventListener listener;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationLogRepository notificationLogRepository;

    @MockitoBean
    private ProviderClient providerClient;

    @BeforeEach
    void setUp() {
        notificationLogRepository.deleteAll();
        notificationRepository.deleteAll();
    }

    @Test
    void anEventReceivedTwiceNotifiesEachRecipientOnce() {
        when(providerClient.findUserId(3L)).thenReturn(Optional.of(900L));

        listener.onDomainEvent(CONFIRMED);
        listener.onDomainEvent(CONFIRMED);

        assertThat(notificationRepository.findAll()).extracting("userId").containsExactlyInAnyOrder(7L, 900L);
    }

    @Test
    void aRetryAfterAProviderServiceFailureDoesNotDuplicateTheClientNotification() {
        when(providerClient.findUserId(3L))
                .thenThrow(new IllegalStateException("Provider Service down"))
                .thenReturn(Optional.of(900L));

        assertThatThrownBy(() -> listener.onDomainEvent(CONFIRMED)).isInstanceOf(IllegalStateException.class);
        listener.onDomainEvent(CONFIRMED);

        assertThat(notificationRepository.findAll()).extracting("userId").containsExactlyInAnyOrder(7L, 900L);
    }

    @Test
    void theFrontendCanCountReadAndDeleteNotifications() throws Exception {
        when(providerClient.findUserId(3L)).thenReturn(Optional.empty());
        listener.onDomainEvent(CONFIRMED);
        Long id = notificationRepository.findAll().get(0).getId();

        mockMvc.perform(get("/api/notifications/user/7/unread-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(1));
        mockMvc.perform(patch("/api/notifications/user/7/read-all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("READ"))
                .andExpect(jsonPath("$[0].category").value("BOOKING_CONFIRMED"))
                .andExpect(jsonPath("$[0].referenceId").value(42))
                .andExpect(jsonPath("$[0].readAt").isNotEmpty());
        mockMvc.perform(patch("/api/notifications/{id}/read", id)).andExpect(status().isOk());
        mockMvc.perform(get("/api/notifications/user/7/unread-count"))
                .andExpect(jsonPath("$.unreadCount").value(0));
        mockMvc.perform(delete("/api/notifications/{id}", id)).andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/notifications/{id}", id)).andExpect(status().isNotFound());
        assertThat(notificationLogRepository.count()).isZero();
    }
}
