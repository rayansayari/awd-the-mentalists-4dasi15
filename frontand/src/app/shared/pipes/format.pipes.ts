import { Pipe, PipeTransform } from '@angular/core';
import { BACKEND_TIME_ZONE, parseIsoDate, parseTimestamp } from '../../core/utils/date';

const MONEY = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 0 });
const MONEY_MILLIMES = new Intl.NumberFormat('fr-FR', {
  minimumFractionDigits: 3,
  maximumFractionDigits: 3,
});

/** 120 → « 120 DT », 45.5 → « 45,500 DT ». */
export function formatMoney(value: number | null | undefined, currency = 'TND'): string {
  if (value === null || value === undefined) {
    return '–';
  }
  const amount = Number(value);
  const text = (Number.isInteger(amount) ? MONEY : MONEY_MILLIMES).format(amount);
  return `${text}\u00a0${currency === 'TND' ? 'DT' : currency}`;
}

@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  transform = formatMoney;
}

const DAY = new Intl.DateTimeFormat('fr-FR', { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric' });
const DAY_LONG = new Intl.DateTimeFormat('fr-FR', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
const MOMENT = new Intl.DateTimeFormat('fr-FR', {
  day: 'numeric',
  month: 'short',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  timeZone: BACKEND_TIME_ZONE,
});

/** Date seule (`LocalDate`) ou horodatage, selon le format. */
@Pipe({ name: 'day' })
export class DayPipe implements PipeTransform {
  transform(value: string | null | undefined, format: 'short' | 'long' | 'moment' = 'short'): string {
    if (!value) {
      return '–';
    }
    if (format === 'moment') {
      return MOMENT.format(parseTimestamp(value));
    }
    return (format === 'long' ? DAY_LONG : DAY).format(parseIsoDate(value.slice(0, 10)));
  }
}

/** « 09:00:00 » → « 09:00 ». */
@Pipe({ name: 'hour' })
export class HourPipe implements PipeTransform {
  transform(value: string | null | undefined): string {
    return value ? value.slice(0, 5) : '–';
  }
}

/** 90 → « 1 h 30 ». */
@Pipe({ name: 'duration' })
export class DurationPipe implements PipeTransform {
  transform(minutes: number): string {
    const hours = Math.floor(minutes / 60);
    const rest = minutes % 60;
    if (hours === 0) {
      return `${rest}\u00a0min`;
    }
    return rest ? `${hours}\u00a0h\u00a0${String(rest).padStart(2, '0')}` : `${hours}\u00a0h`;
  }
}

const RELATIVE = new Intl.RelativeTimeFormat('fr-FR', { numeric: 'auto' });

/** « il y a 5 minutes », puis la date au-delà d'une semaine. */
@Pipe({ name: 'ago' })
export class AgoPipe implements PipeTransform {
  transform(value: string | null | undefined, now = Date.now()): string {
    if (!value) {
      return '–';
    }
    const minutes = Math.round((parseTimestamp(value).getTime() - now) / 60_000);
    if (Math.abs(minutes) < 1) {
      return "à l'instant";
    }
    if (Math.abs(minutes) < 60) {
      return RELATIVE.format(minutes, 'minute');
    }
    if (Math.abs(minutes) < 24 * 60) {
      return RELATIVE.format(Math.round(minutes / 60), 'hour');
    }
    if (Math.abs(minutes) < 7 * 24 * 60) {
      return RELATIVE.format(Math.round(minutes / 1440), 'day');
    }
    return MOMENT.format(parseTimestamp(value));
  }
}
