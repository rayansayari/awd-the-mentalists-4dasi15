import {
  BookingStatus,
  DayOfWeek,
  NotificationCategory,
  NotificationStatus,
  PaymentMethod,
  PaymentStatus,
  ProviderStatus,
  Role,
  ServiceStatus,
} from '../core/models';
import type { IconName } from './components/icon';

export type Tone = 'neutral' | 'info' | 'ok' | 'warn' | 'danger';

export interface StatusLabel {
  text: string;
  tone: Tone;
  icon: IconName;
}

export const BOOKING_STATUS: Record<BookingStatus, StatusLabel> = {
  PENDING: { text: 'En attente', tone: 'warn', icon: 'clock' },
  CONFIRMED: { text: 'Confirmée', tone: 'info', icon: 'calendar-check' },
  COMPLETED: { text: 'Terminée', tone: 'ok', icon: 'circle-check' },
  CANCELLED: { text: 'Annulée', tone: 'danger', icon: 'circle-x' },
};

export const PAYMENT_STATUS: Record<PaymentStatus, StatusLabel> = {
  PENDING: { text: 'En cours', tone: 'warn', icon: 'clock' },
  SUCCEEDED: { text: 'Payé', tone: 'ok', icon: 'circle-check' },
  FAILED: { text: 'Refusé', tone: 'danger', icon: 'circle-x' },
  REFUNDED: { text: 'Remboursé', tone: 'neutral', icon: 'undo' },
};

export const PROVIDER_STATUS: Record<ProviderStatus, StatusLabel> = {
  PENDING: { text: 'À activer', tone: 'warn', icon: 'clock' },
  ACTIVE: { text: 'Actif', tone: 'ok', icon: 'circle-check' },
  SUSPENDED: { text: 'Suspendu', tone: 'danger', icon: 'circle-x' },
  INACTIVE: { text: 'Inactif', tone: 'neutral', icon: 'circle-x' },
};

export const SERVICE_STATUS: Record<ServiceStatus, StatusLabel> = {
  Available: { text: 'Disponible', tone: 'ok', icon: 'circle-check' },
  Inavailable: { text: 'Indisponible', tone: 'neutral', icon: 'circle-x' },
};

export const NOTIFICATION_STATUS: Record<NotificationStatus, StatusLabel> = {
  PENDING: { text: 'En attente', tone: 'warn', icon: 'clock' },
  SENT: { text: 'Envoyée', tone: 'info', icon: 'send' },
  FAILED: { text: 'Échec', tone: 'danger', icon: 'circle-x' },
  READ: { text: 'Lue', tone: 'ok', icon: 'check' },
};

export const ROLE_LABEL: Record<Role, StatusLabel> = {
  CLIENT: { text: 'Client', tone: 'info', icon: 'user' },
  PROVIDER: { text: 'Prestataire', tone: 'ok', icon: 'briefcase' },
  ADMIN: { text: 'Administrateur', tone: 'warn', icon: 'shield' },
};

const STATUS_LABELS = {
  booking: BOOKING_STATUS,
  payment: PAYMENT_STATUS,
  provider: PROVIDER_STATUS,
  service: SERVICE_STATUS,
  notification: NOTIFICATION_STATUS,
  role: ROLE_LABEL,
};
export type StatusKind = keyof typeof STATUS_LABELS;

export function statusLabel(kind: StatusKind, value: string): StatusLabel {
  const labels = STATUS_LABELS[kind] as Record<string, StatusLabel>;
  return labels[value] ?? { text: value, tone: 'neutral', icon: 'circle-help' };
}

export const PAYMENT_METHOD: Record<PaymentMethod, string> = {
  CARD: 'Carte bancaire',
  BANK_TRANSFER: 'Virement bancaire',
};

export const DAYS: { value: DayOfWeek; label: string }[] = [
  { value: 'MONDAY', label: 'Lundi' },
  { value: 'TUESDAY', label: 'Mardi' },
  { value: 'WEDNESDAY', label: 'Mercredi' },
  { value: 'THURSDAY', label: 'Jeudi' },
  { value: 'FRIDAY', label: 'Vendredi' },
  { value: 'SATURDAY', label: 'Samedi' },
  { value: 'SUNDAY', label: 'Dimanche' },
];

export const NOTIFICATION_ICON: Record<NotificationCategory, IconName> = {
  ACCOUNT_CREATED: 'user',
  BOOKING_CREATED: 'calendar',
  BOOKING_CONFIRMED: 'calendar-check',
  BOOKING_CANCELLED: 'circle-x',
  BOOKING_COMPLETED: 'circle-check',
  PAYMENT_SUCCEEDED: 'credit-card',
  PAYMENT_FAILED: 'alert',
  PAYMENT_REFUNDED: 'undo',
};

/** Niveaux proposés ; le backend accepte un texte libre de 50 caractères. */
export const EXPERIENCE_LEVELS = [
  { value: 'JUNIOR', label: 'Débutant' },
  { value: 'INTERMEDIATE', label: 'Confirmé' },
  { value: 'EXPERT', label: 'Expert' },
];

export const experienceLabel = (value: string): string =>
  EXPERIENCE_LEVELS.find((level) => level.value === value.toUpperCase())?.label ?? value;
