package com.awd.monolith.notification.service;

import com.awd.monolith.notification.dto.NotificationResponse;
import com.awd.monolith.notification.dto.SendNotificationRequest;

import java.util.List;

/**
 * Application service contract for managing notifications.
 */
public interface NotificationService {

    NotificationResponse sendNotification(SendNotificationRequest request);

    List<NotificationResponse> getNotificationsByUserId(Long userId);

    NotificationResponse getNotificationById(Long id);

    List<NotificationResponse> getUnreadNotificationsByUserId(Long userId);

    NotificationResponse markAsRead(Long id);
}
