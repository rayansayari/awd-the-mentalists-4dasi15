import { HttpErrorResponse } from '@angular/common/http';
import { FormControl, FormGroup } from '@angular/forms';
import { Availability } from '../models';
import { fakeJwt } from '../../testing/fixtures';
import { ApiError, toApiError } from './api-error';
import { AgoPipe, DayPipe } from '../../shared/pipes/format.pipes';
import { addDays, bookingStart, minutesToTime, parseIsoDate, parseTimestamp, startOfWeek, timeToMinutes, toIsoDate } from './date';
import { applyServerErrors, matchValidator, notBlank, startBeforeEnd } from './forms';
import { decodeJwt, isJwtExpired } from './jwt';
import { buildSlots, dayOfWeek } from './slots';
import { countBy, groupByMonth } from './stats';

describe('dates', () => {
  it('garde le jour local, sans passer par UTC', () => {
    expect(toIsoDate(new Date(2026, 11, 27, 0, 5))).toBe('2026-12-27');
    expect(toIsoDate(parseIsoDate('2026-03-01'))).toBe('2026-03-01');
  });

  it("franchit la fin du mois et de l'année", () => {
    expect(toIsoDate(addDays(parseIsoDate('2026-12-31'), 1))).toBe('2027-01-01');
  });

  it('commence la semaine le lundi, même un dimanche', () => {
    expect(toIsoDate(startOfWeek(parseIsoDate('2026-12-27')))).toBe('2026-12-21');
    expect(toIsoDate(startOfWeek(parseIsoDate('2026-12-21')))).toBe('2026-12-21');
  });

  it("lit les horodatages du backend à l'heure de Tunis, quel que soit le fuseau de l'ordinateur", () => {
    expect(parseTimestamp('2026-12-27T17:05:00.123456').toISOString()).toBe('2026-12-27T16:05:00.123Z');
    expect(parseTimestamp('2026-12-27T16:05:00Z').toISOString()).toBe('2026-12-27T16:05:00.000Z');
    expect(new DayPipe().transform('2026-12-27T17:05:00', 'moment')).toContain('17:05');
    expect(new DayPipe().transform('2026-12-27T00:30:00')).toContain('27');
    const now = Date.parse('2026-12-27T16:10:00Z');
    expect(new AgoPipe().transform('2026-12-27T17:05:00', now)).toBe('il y a 5 minutes');
  });

  it('convertit les heures du backend', () => {
    expect(timeToMinutes('09:30:00')).toBe(570);
    expect(minutesToTime(570)).toBe('09:30');
    expect(bookingStart({ bookingDate: '2026-12-30', startTime: '14:15:00' })).toEqual(new Date(2026, 11, 30, 14, 15));
  });
});

describe('créneaux', () => {
  const now = new Date(2026, 11, 27, 9, 10);
  // Le 28 décembre 2026 est un lundi.
  const monday = (startTime: string, endTime: string, isAvailable = true): Availability => ({
    id: 1,
    providerId: 3,
    dayOfWeek: 'MONDAY',
    startTime,
    endTime,
    isAvailable,
  });

  it('connaît le jour de la semaine au format du backend', () => {
    expect(dayOfWeek('2026-12-28')).toBe('MONDAY');
    expect(dayOfWeek('2026-12-27')).toBe('SUNDAY');
  });

  it('ne propose que des créneaux qui tiennent en entier dans une disponibilité', () => {
    expect(buildSlots('2026-12-28', 60, [monday('08:00:00', '10:00:00')], now)).toEqual([
      { start: '08:00', end: '09:00' },
      { start: '08:30', end: '09:30' },
      { start: '09:00', end: '10:00' },
    ]);
    expect(buildSlots('2026-12-28', 180, [monday('08:00:00', '10:00:00')], now)).toEqual([]);
  });

  it('ignore les plages fermées et les autres jours', () => {
    expect(buildSlots('2026-12-28', 60, [monday('08:00:00', '10:00:00', false)], now)).toEqual([]);
    expect(buildSlots('2026-12-29', 60, [monday('08:00:00', '10:00:00')], now)).toEqual([]);
  });

  it('sans disponibilité publiée, propose la journée de 8 h à 18 h', () => {
    const slots = buildSlots('2026-12-28', 60, [], now);
    expect(slots[0].start).toBe('08:00');
    expect(slots.at(-1)?.end).toBe('18:00');
  });

  it('écarte les jours passés et les heures déjà passées aujourd’hui', () => {
    expect(buildSlots('2026-12-26', 60, [], now)).toEqual([]);
    expect(buildSlots('2026-12-27', 60, [], now)[0].start).toBe('09:30');
  });
});

describe('jeton JWT', () => {
  it('lit les claims, accents compris', () => {
    const claims = decodeJwt(fakeJwt({ id: 4, role: 'PROVIDER', email: 'zoé@example.com' }));
    expect(claims).toMatchObject({ id: 4, role: 'PROVIDER', email: 'zoé@example.com' });
  });

  it('traite un jeton illisible comme expiré', () => {
    expect(decodeJwt('nimporte.quoi')).toBeNull();
    expect(isJwtExpired('nimporte.quoi')).toBe(true);
  });

  it('tient compte de la marge', () => {
    const token = fakeJwt({ id: 1, role: 'CLIENT', exp: 1000 });
    expect(isJwtExpired(token, 0, 990_000)).toBe(false);
    expect(isJwtExpired(token, 15, 990_000)).toBe(true);
    expect(isJwtExpired(token, 0, 1_000_000)).toBe(true);
  });
});

describe('erreurs HTTP', () => {
  const http = (status: number, error: unknown) => toApiError(new HttpErrorResponse({ status, error }));

  it('garde le message métier du backend', () => {
    expect(http(409, { message: 'Ce créneau est déjà réservé' }).message).toBe('Ce créneau est déjà réservé');
  });

  it('traduit les messages anglais connus', () => {
    expect(http(401, { message: 'Invalid email or password' }).message).toBe('E-mail ou mot de passe incorrect.');
  });

  it("n'affiche jamais le détail d'une erreur 500", () => {
    expect(http(500, { message: 'NullPointerException at com.reserv' }).message).not.toContain('NullPointer');
  });

  it('explique une Gateway injoignable', () => {
    const error = http(0, null);
    expect(error.isNetwork).toBe(true);
    expect(error.message).toContain('Gateway');
  });

  it.each(['validationErrors', 'details', 'fieldErrors'])('lit les champs dans %s', (key) => {
    expect(http(400, { message: 'Validation failed', [key]: { email: 'Email must be valid' } }).fields).toEqual({
      email: "L'e-mail n'est pas valide.",
    });
  });

  it('ne casse pas sur une page HTML', () => {
    expect(http(502, '<html></html>').fields).toEqual({});
  });
});

describe('formulaires', () => {
  it('place les erreurs du backend sur le bon champ', () => {
    const form = new FormGroup({ email: new FormControl('x') });
    applyServerErrors(form, new ApiError(400, '', { email: 'Déjà utilisé', inconnu: 'x' }));
    expect(form.get('email')?.errors).toEqual({ server: 'Déjà utilisé' });
    expect(form.get('email')?.touched).toBe(true);
  });

  it('contrôle les paires de champs', () => {
    const pair = new FormGroup(
      { a: new FormControl('un'), b: new FormControl('deux') },
      { validators: matchValidator('a', 'b') },
    );
    expect(pair.errors).toEqual({ mismatch: true });
    const hours = new FormGroup(
      { startTime: new FormControl('10:00'), endTime: new FormControl('10:00') },
      { validators: startBeforeEnd },
    );
    expect(hours.errors).toEqual({ timeOrder: true });
  });

  it("refuse un texte fait d'espaces", () => {
    expect(new FormControl('   ', notBlank).errors).toEqual({ required: true });
    expect(new FormControl('ok', notBlank).errors).toBeNull();
  });
});

describe('statistiques', () => {
  it('regroupe par mois, mois vides compris', () => {
    const items = [
      { on: '2026-12-02', amount: 10 },
      { on: '2026-12-20T08:00:00', amount: 5 },
      { on: '2026-10-01', amount: 3 },
      { on: '2025-12-01', amount: 99 },
    ];
    const points = groupByMonth(items, (item) => item.on, (item) => item.amount, 3, new Date(2026, 11, 27));
    expect(points.map((point) => point.value)).toEqual([3, 0, 15]);
    expect(points[2].hint).toBe('décembre 2026');
  });

  it('classe du plus fréquent au moins fréquent', () => {
    expect(countBy(['a', 'b', 'b'], (item) => item)).toEqual([
      { label: 'b', value: 2 },
      { label: 'a', value: 1 },
    ]);
  });
});
