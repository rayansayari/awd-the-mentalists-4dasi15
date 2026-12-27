package com.awd.monolith.notification.entity;

/**
 * Business event at the origin of a notification.
 */
public enum NotificationCategory {
    ACCOUNT_CREATED,
    BOOKING_CREATED,
    BOOKING_CONFIRMED,
    BOOKING_CANCELLED,
    BOOKING_COMPLETED,
    PAYMENT_SUCCEEDED,
    PAYMENT_FAILED,
    PAYMENT_REFUNDED
}
