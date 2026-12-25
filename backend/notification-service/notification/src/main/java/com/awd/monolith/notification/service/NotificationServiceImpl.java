package com.awd.monolith.notification.service;

import com.awd.monolith.notification.dto.NotificationResponse;
import com.awd.monolith.notification.dto.SendNotificationRequest;
import com.awd.monolith.notification.entity.Notification;
import com.awd.monolith.notification.entity.NotificationLog;
import com.awd.monolith.notification.entity.NotificationStatus;
import com.awd.monolith.notification.exception.ResourceNotFoundException;
import com.awd.monolith.notification.repository.NotificationLogRepository;
import com.awd.monolith.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Default {@link NotificationService} implementation using JPA persistence
 * and a stubbed dispatch step ready for future channel providers.
 */
@Service
@Transactional(readOnly = true)
public class NotificationServiceImpl implements NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationLogRepository notificationLogRepository;

    public NotificationServiceImpl(
            NotificationRepository notificationRepository,
            NotificationLogRepository notificationLogRepository
    ) {
        this.notificationRepository = notificationRepository;
        this.notificationLogRepository = notificationLogRepository;
    }

    @Override
    @Transactional
    public NotificationResponse sendNotification(SendNotificationRequest request) {
        Notification notification = new Notification(
                request.userId(),
                request.title(),
                request.message(),
                request.type()
        );
        notification.send();

        Notification saved = notificationRepository.save(notification);
        notificationLogRepository.save(
                new NotificationLog(saved.getId(), saved.getType().name(), "SENT_STUB")
        );
        return NotificationResponse.from(saved);
    }

    @Override
    public List<NotificationResponse> getNotificationsByUserId(Long userId) {
        List<Notification> notifications = notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        if (notifications.isEmpty()) {
            throw new ResourceNotFoundException("No notifications found for user with id: " + userId);
        }
        return notifications.stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Override
    public NotificationResponse getNotificationById(Long id) {
        Notification notification = findNotificationOrThrow(id);
        return NotificationResponse.from(notification);
    }

    @Override
    public List<NotificationResponse> getUnreadNotificationsByUserId(Long userId) {
        return notificationRepository
                .findByUserIdAndStatusNotOrderByCreatedAtDesc(userId, NotificationStatus.READ)
                .stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public NotificationResponse markAsRead(Long id) {
        Notification notification = findNotificationOrThrow(id);
        notification.markAsRead();
        Notification saved = notificationRepository.save(notification);
        return NotificationResponse.from(saved);
    }

    private Notification findNotificationOrThrow(Long id) {
        return notificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + id));
    }
}
