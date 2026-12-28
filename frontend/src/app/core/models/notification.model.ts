/** Contrats du notification-service (`/api/notifications`). */
export type NotificationType = 'EMAIL' | 'SYSTEM';
export type NotificationStatus = 'PENDING' | 'SENT' | 'FAILED' | 'READ';
export type NotificationCategory =
  | 'ACCOUNT_CREATED'
  | 'BOOKING_CREATED'
  | 'BOOKING_CONFIRMED'
  | 'BOOKING_CANCELLED'
  | 'BOOKING_COMPLETED'
  | 'PAYMENT_SUCCEEDED'
  | 'PAYMENT_FAILED'
  | 'PAYMENT_REFUNDED';

export interface AppNotification {
  id: number;
  userId: number;
  title: string;
  message: string;
  type: NotificationType;
  status: NotificationStatus;
  createdAt: string;
  sentAt: string | null;
  readAt: string | null;
  /** Nulle pour un message envoyé à la main par un ADMIN. */
  category: NotificationCategory | null;
  /** Identifiant de la réservation ou du paiement concerné. */
  referenceId: number | null;
}

export interface UnreadCount {
  userId: number;
  unreadCount: number;
}

export interface SendNotificationRequest {
  userId: number;
  title: string;
  message: string;
  type: NotificationType;
}
