import { Availability, DayOfWeek } from '../models';
import { minutesToTime, parseIsoDate, timeToMinutes, toIsoDate } from './date';

const DAYS: DayOfWeek[] = [
  'SUNDAY',
  'MONDAY',
  'TUESDAY',
  'WEDNESDAY',
  'THURSDAY',
  'FRIDAY',
  'SATURDAY',
];

/** Plage proposée quand le prestataire n'a publié aucune disponibilité (le backend accepte alors toute heure). */
const OPEN_DAY = { start: 8 * 60, end: 18 * 60 };
const LAST_MINUTE = 23 * 60 + 59;

export interface TimeSlot {
  start: string;
  end: string;
}

export function dayOfWeek(isoDate: string): DayOfWeek {
  return DAYS[parseIsoDate(isoDate).getDay()];
}

/**
 * Heures de début possibles pour une prestation de `duration` minutes, selon la même règle que
 * `BookingExternalValidator` : le créneau entier doit tenir dans une disponibilité ouverte du jour.
 * Les créneaux déjà réservés ne sont pas connus ici : le backend les refuse avec un 409.
 */
export function buildSlots(
  isoDate: string,
  duration: number,
  availabilities: readonly Availability[],
  now: Date = new Date(),
  step = 30,
): TimeSlot[] {
  const today = toIsoDate(now);
  if (isoDate < today || duration <= 0) {
    return [];
  }
  const earliest = isoDate === today ? now.getHours() * 60 + now.getMinutes() + 1 : 0;
  const ranges = availabilities.length
    ? availabilities
        .filter((slot) => slot.isAvailable && slot.dayOfWeek === dayOfWeek(isoDate))
        .map((slot) => ({ start: timeToMinutes(slot.startTime), end: timeToMinutes(slot.endTime) }))
    : [OPEN_DAY];

  const starts = new Set<number>();
  for (const range of ranges) {
    for (let start = range.start; start + duration <= Math.min(range.end, LAST_MINUTE); start += step) {
      if (start >= earliest) {
        starts.add(start);
      }
    }
  }
  return [...starts]
    .sort((a, b) => a - b)
    .map((start) => ({ start: minutesToTime(start), end: minutesToTime(start + duration) }));
}
