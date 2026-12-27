package com.awd.monolith.notification.controller;

import com.awd.monolith.notification.config.SecurityConfig;
import com.awd.monolith.notification.dto.NotificationResponse;
import com.awd.monolith.notification.dto.SendNotificationRequest;
import com.awd.monolith.notification.entity.NotificationStatus;
import com.awd.monolith.notification.entity.NotificationType;
import com.awd.monolith.notification.exception.ResourceNotFoundException;
import com.awd.monolith.notification.security.KeycloakJwtAuthenticationConverter;
import com.awd.monolith.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
@Import({SecurityConfig.class, KeycloakJwtAuthenticationConverter.class})
@WithMockUser(roles = "ADMIN")
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationService notificationService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void sendNotificationReturns202Accepted() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 11, 29, 23, 30);
        NotificationResponse response = new NotificationResponse(
                1L,
                42L,
                "Booking Confirmed",
                "Your booking #100 has been confirmed.",
                NotificationType.EMAIL,
                NotificationStatus.SENT,
                now,
                now
        );
        when(notificationService.sendNotification(any(SendNotificationRequest.class))).thenReturn(response);

        String payload = """
                {
                  "userId": 42,
                  "title": "Booking Confirmed",
                  "message": "Your booking #100 has been confirmed.",
                  "type": "EMAIL"
                }
                """;

        mockMvc.perform(post("/api/notifications/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.userId").value(42))
                .andExpect(jsonPath("$.title").value("Booking Confirmed"))
                .andExpect(jsonPath("$.message").value("Your booking #100 has been confirmed."))
                .andExpect(jsonPath("$.type").value("EMAIL"))
                .andExpect(jsonPath("$.status").value("SENT"));

        verify(notificationService).sendNotification(new SendNotificationRequest(
                42L,
                "Booking Confirmed",
                "Your booking #100 has been confirmed.",
                NotificationType.EMAIL
        ));
    }

    @Test
    void sendNotificationWithInvalidPayloadReturns400BadRequest() throws Exception {
        String invalidPayload = """
                {
                  "userId": -5,
                  "title": "",
                  "message": "   ",
                  "type": null
                }
                """;

        mockMvc.perform(post("/api/notifications/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.userId").exists())
                .andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.message").exists())
                .andExpect(jsonPath("$.fieldErrors.type").exists());

        verifyNoInteractions(notificationService);
    }

    @Test
    void sendNotificationWithInvalidEnumReturns400BadRequest() throws Exception {
        String malformedPayload = """
                {
                  "userId": 1,
                  "title": "Test",
                  "message": "Hello",
                  "type": "SMS"
                }
                """;

        mockMvc.perform(post("/api/notifications/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(malformedPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verifyNoInteractions(notificationService);
    }

    @Test
    void getNotificationsByUserIdReturns200Ok() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 11, 29, 23, 30);
        List<NotificationResponse> responses = List.of(
                new NotificationResponse(1L, 42L, "Title 1", "Body 1", NotificationType.SYSTEM, NotificationStatus.SENT, now, now),
                new NotificationResponse(2L, 42L, "Title 2", "Body 2", NotificationType.EMAIL, NotificationStatus.READ, now, now)
        );
        when(notificationService.getNotificationsByUserId(42L)).thenReturn(responses);

        mockMvc.perform(get("/api/notifications/user/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[1].status").value("READ"));
    }

    @Test
    void getNotificationsByUserIdReturns404WhenNoneFound() throws Exception {
        when(notificationService.getNotificationsByUserId(99L))
                .thenThrow(new ResourceNotFoundException("No notifications found for user with id: 99"));

        mockMvc.perform(get("/api/notifications/user/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("No notifications found for user with id: 99"));
    }

    @Test
    void getNotificationByIdReturns200Ok() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 11, 29, 23, 30);
        NotificationResponse response = new NotificationResponse(
                10L, 42L, "Alert", "Body", NotificationType.SYSTEM, NotificationStatus.SENT, now, now
        );
        when(notificationService.getNotificationById(10L)).thenReturn(response);

        mockMvc.perform(get("/api/notifications/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.userId").value(42))
                .andExpect(jsonPath("$.title").value("Alert"));
    }

    @Test
    void getNotificationByIdReturns404WhenNotFound() throws Exception {
        when(notificationService.getNotificationById(999L))
                .thenThrow(new ResourceNotFoundException("Notification not found with id: 999"));

        mockMvc.perform(get("/api/notifications/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void getUnreadNotificationsByUserIdReturns200Ok() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 11, 29, 23, 30);
        List<NotificationResponse> unread = List.of(
                new NotificationResponse(3L, 42L, "Unread", "Check this", NotificationType.SYSTEM, NotificationStatus.SENT, now, now)
        );
        when(notificationService.getUnreadNotificationsByUserId(42L)).thenReturn(unread);

        mockMvc.perform(get("/api/notifications/user/42/unread"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("SENT"));
    }

    @Test
    void markAsReadReturns200Ok() throws Exception {
        LocalDateTime now = LocalDateTime.of(2026, 11, 29, 23, 30);
        NotificationResponse read = new NotificationResponse(
                5L, 42L, "Done", "Read body", NotificationType.SYSTEM, NotificationStatus.READ, now, now
        );
        when(notificationService.markAsRead(5L)).thenReturn(read);

        mockMvc.perform(put("/api/notifications/5/read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.status").value("READ"));
    }

    @Test
    void markAsReadReturns404WhenNotFound() throws Exception {
        when(notificationService.markAsRead(404L))
                .thenThrow(new ResourceNotFoundException("Notification not found with id: 404"));

        mockMvc.perform(put("/api/notifications/404/read"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
