/** Outils pour les `LocalDate` (AAAA-MM-JJ) et `LocalTime` (HH:mm:ss) du backend, sans décalage de fuseau. */

export function toIsoDate(date: Date): string {
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${date.getFullYear()}-${month}-${day}`;
}

export function parseIsoDate(value: string): Date {
  const [year, month, day] = value.split('-').map(Number);
  return new Date(year, month - 1, day);
}

/** Fuseau du backend (`TZ` dans docker-compose). La Tunisie n'a pas d'heure d'été. */
export const BACKEND_TIME_ZONE = 'Africa/Tunis';
const BACKEND_OFFSET = '+01:00';

/**
 * Horodatage du backend. La plupart des services l'envoient sans fuseau (`LocalDateTime`) : il est
 * alors à l'heure de Tunis, quel que soit le réglage de l'ordinateur.
 */
export function parseTimestamp(value: string): Date {
  return new Date(/(Z|[+-]\d{2}:\d{2})$/.test(value) ? value : value + BACKEND_OFFSET);
}

export function addDays(date: Date, days: number): Date {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate() + days);
}

/** Lundi de la semaine qui contient `date`. */
export function startOfWeek(date: Date): Date {
  return addDays(date, -((date.getDay() + 6) % 7));
}

export function timeToMinutes(value: string): number {
  const [hours, minutes] = value.split(':').map(Number);
  return hours * 60 + minutes;
}

export function minutesToTime(total: number): string {
  return `${String(Math.floor(total / 60)).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
}

/** Début d'une réservation, dans le fuseau local. */
export function bookingStart(booking: { bookingDate: string; startTime: string }): Date {
  const date = parseIsoDate(booking.bookingDate);
  const minutes = timeToMinutes(booking.startTime);
  date.setHours(Math.floor(minutes / 60), minutes % 60, 0, 0);
  return date;
}
