import { Booking, BookingStatus, Payment } from '../../core/models';
import { bookingStart, toIsoDate } from '../../core/utils/date';

/** Règles d'affichage des actions. Elles suivent celles du backend, qui garde le dernier mot. */

export const serviceName = (booking: Booking): string => booking.serviceName ?? `Service n° ${booking.serviceId}`;

export const providerName = (booking: Booking): string =>
  booking.providerName ?? `Prestataire n° ${booking.providerId}`;

export const isOpen = (status: BookingStatus): boolean => status === 'PENDING' || status === 'CONFIRMED';

/** Le backend refuse toute modification dont la date est passée. */
export const isEditable = (booking: Booking, today = toIsoDate(new Date())): boolean =>
  isOpen(booking.status) && booking.bookingDate >= today;

/** Un paiement refusé peut être relancé. */
export const canPay = (booking: Booking, payment: Payment | null | undefined): boolean =>
  isOpen(booking.status) && booking.totalPrice > 0 && (!payment || payment.status === 'FAILED');

export const isUpcoming = (booking: Booking, now = new Date()): boolean =>
  isOpen(booking.status) && bookingStart(booking) >= now;

export const byDateAsc = (a: Booking, b: Booking): number =>
  bookingStart(a).getTime() - bookingStart(b).getTime();
