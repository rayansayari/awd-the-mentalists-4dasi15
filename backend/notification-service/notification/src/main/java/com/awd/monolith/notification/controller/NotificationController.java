package com.awd.monolith.notification.controller;

import com.awd.monolith.notification.dto.UnreadCountResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import com.awd.monolith.notification.dto.NotificationResponse;
import com.awd.monolith.notification.dto.SendNotificationRequest;
import com.awd.monolith.notification.service.NotificationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller exposing notification creation, retrieval, and read-status endpoints.
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /**
     * Accepts a notification creation/send request, persists it, and returns 202 Accepted.
     */
    @PostMapping("/send")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<NotificationResponse> sendNotification(
            @Valid @RequestBody SendNotificationRequest request
    ) {
        NotificationResponse response = notificationService.sendNotification(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    /**
     * Lists the notifications of all users, newest first (admin only).
     */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<NotificationResponse>> getAllNotifications() {
        return ResponseEntity.ok(notificationService.getAllNotifications());
    }

    /**
     * Lists all notifications for the specified user, ordered newest first.
     */
    @GetMapping("/user/{userId}")
    @PreAuthorize("hasRole('ADMIN') or #userId.toString() == authentication.name")
    public ResponseEntity<List<NotificationResponse>> getNotificationsByUserId(
            @PathVariable Long userId
    ) {
        return ResponseEntity.ok(notificationService.getNotificationsByUserId(userId));
    }

    /**
     * Retrieves a single notification by its ID.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or @notificationAccess.isOwner(#id, authentication)")
    public ResponseEntity<NotificationResponse> getNotificationById(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(notificationService.getNotificationById(id));
    }

    /**
     * Lists unread notifications for the specified user.
     */
    @GetMapping("/user/{userId}/unread")
    @PreAuthorize("hasRole('ADMIN') or #userId.toString() == authentication.name")
    public ResponseEntity<List<NotificationResponse>> getUnreadNotificationsByUserId(
            @PathVariable Long userId
    ) {
        return ResponseEntity.ok(notificationService.getUnreadNotificationsByUserId(userId));
    }

    /**
     * Marks a notification as read.
     */
    @RequestMapping(path = "/{id}/read", method = {RequestMethod.PUT, RequestMethod.PATCH})
    @PreAuthorize("hasRole('ADMIN') or @notificationAccess.isOwner(#id, authentication)")
    public ResponseEntity<NotificationResponse> markAsRead(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(notificationService.markAsRead(id));
    }

    /**
     * Counts the unread notifications of the specified user.
     */
    @GetMapping("/user/{userId}/unread-count")
    @PreAuthorize("hasRole('ADMIN') or #userId.toString() == authentication.name")
    public ResponseEntity<UnreadCountResponse> countUnreadNotifications(
            @PathVariable Long userId
    ) {
        return ResponseEntity.ok(new UnreadCountResponse(userId, notificationService.countUnreadNotifications(userId)));
    }

    /**
     * Marks all notifications of the specified user as read.
     */
    @PatchMapping("/user/{userId}/read-all")
    @PreAuthorize("hasRole('ADMIN') or #userId.toString() == authentication.name")
    public ResponseEntity<List<NotificationResponse>> markAllAsRead(
            @PathVariable Long userId
    ) {
        return ResponseEntity.ok(notificationService.markAllAsRead(userId));
    }

    /**
     * Deletes a notification and its delivery log.
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or @notificationAccess.isOwner(#id, authentication)")
    public ResponseEntity<Void> deleteNotification(
            @PathVariable Long id
    ) {
        notificationService.deleteNotification(id);
        return ResponseEntity.noContent().build();
    }
}
