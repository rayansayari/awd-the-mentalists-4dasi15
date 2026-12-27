package com.awd.monolith.notification.dto;

/**
 * Number of unread notifications of a user.
 */
public record UnreadCountResponse(Long userId, long unreadCount) {
}
