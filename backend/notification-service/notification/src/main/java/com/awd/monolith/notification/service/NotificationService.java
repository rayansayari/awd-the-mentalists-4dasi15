package com.awd.monolith.notification.service;

import com.awd.monolith.notification.event.NotificationMessage;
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

    /**
     * Creates the notification of an event, unless this user already received it for the same event.
     */
    void notifyFromEvent(NotificationMessage message);

    List<NotificationResponse> getAllNotifications();

    long countUnreadNotifications(Long userId);

    /**
     * Marks all notifications of a user as read and returns the ones that were unread.
     */
    List<NotificationResponse> markAllAsRead(Long userId);

    void deleteNotification(Long id);
}
