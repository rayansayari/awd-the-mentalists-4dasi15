import { fakeBooking, fakePayment } from '../../testing/fixtures';
import { byDateAsc, canPay, isEditable, isUpcoming, serviceName } from './booking-rules';

describe('règles des réservations', () => {
  it('une réservation ouverte se paie, un paiement refusé se relance', () => {
    expect(canPay(fakeBooking(), null)).toBe(true);
    expect(canPay(fakeBooking(), fakePayment({ status: 'FAILED' }))).toBe(true);
    expect(canPay(fakeBooking(), fakePayment())).toBe(false);
    expect(canPay(fakeBooking({ status: 'CANCELLED' }), null)).toBe(false);
  });

  it('seule une réservation ouverte et non passée se modifie', () => {
    expect(isEditable(fakeBooking(), '2026-12-30')).toBe(true);
    expect(isEditable(fakeBooking(), '2026-12-31')).toBe(false);
    expect(isEditable(fakeBooking({ status: 'COMPLETED' }), '2026-12-01')).toBe(false);
  });

  it('distingue ce qui est à venir de ce qui est passé, à la minute près', () => {
    expect(isUpcoming(fakeBooking(), new Date(2026, 11, 30, 8, 59))).toBe(true);
    expect(isUpcoming(fakeBooking(), new Date(2026, 11, 30, 9, 1))).toBe(false);
  });

  it('trie par date puis par heure et nomme un service supprimé', () => {
    const list = [fakeBooking({ startTime: '11:00:00' }), fakeBooking(), fakeBooking({ bookingDate: '2026-12-29' })];
    expect(list.sort(byDateAsc).map((item) => item.bookingDate + item.startTime)).toEqual([
      '2026-12-2909:00:00',
      '2026-12-3009:00:00',
      '2026-12-3011:00:00',
    ]);
    expect(serviceName(fakeBooking({ serviceName: null }))).toBe('Service n° 5');
  });
});
