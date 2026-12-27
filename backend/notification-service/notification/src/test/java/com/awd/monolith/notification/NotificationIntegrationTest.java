package com.awd.monolith.notification;

import com.awd.monolith.notification.entity.NotificationLog;
import com.awd.monolith.notification.repository.NotificationLogRepository;
import com.awd.monolith.notification.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(roles = "ADMIN")
class NotificationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationLogRepository notificationLogRepository;

    @BeforeEach
    void setUp() {
        notificationLogRepository.deleteAll();
        notificationRepository.deleteAll();
    }

    @Test
    void fullNotificationLifecycleWorksEndToEnd() throws Exception {
        String sendPayload = """
                {
                  "userId": 1001,
                  "title": "New Booking",
                  "message": "Provider accepted your booking.",
                  "type": "SYSTEM"
                }
                """;

        MvcResult sendResult = mockMvc.perform(post("/api/notifications/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sendPayload))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.userId").value(1001))
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.sentAt").isNotEmpty())
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(sendResult.getResponse().getContentAsString());
        long notificationId = createdJson.get("id").asLong();

        List<NotificationLog> logs = notificationLogRepository.findByNotificationIdOrderByAttemptedAtDesc(notificationId);
        assertThat(logs).hasSize(1);
        assertThat(logs.get(0).getChannel()).isEqualTo("SYSTEM");
        assertThat(logs.get(0).getResult()).isEqualTo("SENT_STUB");

        mockMvc.perform(get("/api/notifications/{id}", notificationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(notificationId))
                .andExpect(jsonPath("$.title").value("New Booking"));

        mockMvc.perform(get("/api/notifications/user/{userId}", 1001))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/notifications/user/{userId}/unread", 1001))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(put("/api/notifications/{id}/read", notificationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READ"));

        mockMvc.perform(get("/api/notifications/user/{userId}/unread", 1001))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/notifications/user/{userId}", 99999))
                .andExpect(status().isNotFound());
    }
}
