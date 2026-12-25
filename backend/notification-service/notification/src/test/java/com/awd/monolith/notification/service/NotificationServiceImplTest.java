package com.awd.monolith.notification.service;

import com.awd.monolith.notification.dto.NotificationResponse;
import com.awd.monolith.notification.dto.SendNotificationRequest;
import com.awd.monolith.notification.entity.Notification;
import com.awd.monolith.notification.entity.NotificationLog;
import com.awd.monolith.notification.entity.NotificationStatus;
import com.awd.monolith.notification.entity.NotificationType;
import com.awd.monolith.notification.exception.ResourceNotFoundException;
import com.awd.monolith.notification.repository.NotificationLogRepository;
import com.awd.monolith.notification.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private NotificationLogRepository notificationLogRepository;

    @InjectMocks
    private NotificationServiceImpl notificationService;

    @Test
    void sendNotificationPersistsNotificationAndAuditLog() {
        SendNotificationRequest request = new SendNotificationRequest(
                7L,
                "Payment Received",
                "Your payment of 50 EUR succeeded.",
                NotificationType.EMAIL
        );

        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification entity = invocation.getArgument(0);
            entity.setId(101L);
            entity.setCreatedAt(LocalDateTime.now());
            return entity;
        });

        NotificationResponse response = notificationService.sendNotification(request);

        assertThat(response.id()).isEqualTo(101L);
        assertThat(response.userId()).isEqualTo(7L);
        assertThat(response.title()).isEqualTo("Payment Received");
        assertThat(response.message()).isEqualTo("Your payment of 50 EUR succeeded.");
        assertThat(response.type()).isEqualTo(NotificationType.EMAIL);
        assertThat(response.status()).isEqualTo(NotificationStatus.SENT);
        assertThat(response.sentAt()).isNotNull();

        ArgumentCaptor<NotificationLog> logCaptor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(notificationLogRepository).save(logCaptor.capture());
        assertThat(logCaptor.getValue().getNotificationId()).isEqualTo(101L);
        assertThat(logCaptor.getValue().getChannel()).isEqualTo("EMAIL");
        assertThat(logCaptor.getValue().getResult()).isEqualTo("SENT_STUB");
    }

    @Test
    void getNotificationsByUserIdThrowsWhenEmpty() {
        when(notificationRepository.findByUserIdOrderByCreatedAtDesc(55L))
                .thenReturn(Collections.emptyList());

        assertThatThrownBy(() -> notificationService.getNotificationsByUserId(55L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("55");
    }

    @Test
    void getNotificationsByUserIdReturnsMappedList() {
        Notification notification = new Notification(55L, "Title", "Body", NotificationType.SYSTEM);
        notification.setId(1L);
        notification.send();
        when(notificationRepository.findByUserIdOrderByCreatedAtDesc(55L))
                .thenReturn(List.of(notification));

        List<NotificationResponse> results = notificationService.getNotificationsByUserId(55L);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).id()).isEqualTo(1L);
        assertThat(results.get(0).status()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void getNotificationByIdThrowsWhenMissing() {
        when(notificationRepository.findById(88L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> notificationService.getNotificationById(88L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("88");
    }

    @Test
    void getUnreadNotificationsByUserIdFiltersReadStatus() {
        Notification unread = new Notification(10L, "Unread", "Msg", NotificationType.SYSTEM);
        unread.setId(2L);
        unread.send();
        when(notificationRepository.findByUserIdAndStatusNotOrderByCreatedAtDesc(10L, NotificationStatus.READ))
                .thenReturn(List.of(unread));

        List<NotificationResponse> results = notificationService.getUnreadNotificationsByUserId(10L);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).status()).isEqualTo(NotificationStatus.SENT);
    }

    @Test
    void markAsReadUpdatesStatusAndPersists() {
        Notification notification = new Notification(10L, "Unread", "Msg", NotificationType.SYSTEM);
        notification.setId(3L);
        notification.send();
        when(notificationRepository.findById(3L)).thenReturn(Optional.of(notification));
        when(notificationRepository.save(notification)).thenReturn(notification);

        NotificationResponse response = notificationService.markAsRead(3L);

        assertThat(response.status()).isEqualTo(NotificationStatus.READ);
        verify(notificationRepository).save(notification);
    }
}
