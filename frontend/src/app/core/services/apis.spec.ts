import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { fakeAuth, fakeBooking } from '../../testing/fixtures';
import { API, GATEWAY_URL } from './api-base';
import { BookingApi } from './booking-api';
import { NotificationApi } from './notification-api';
import { ReviewApi } from './review-api';
import { SESSION_KEY } from './token-storage';

describe('services API', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.setItem(SESSION_KEY, JSON.stringify(fakeAuth('CLIENT')));
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
  });
  afterEach(() => http.verify());

  it('passent tous par la Gateway', () => {
    expect(GATEWAY_URL).toBe('http://localhost:9090');
    for (const url of Object.values(API)) {
      expect(url.startsWith('http://localhost:9090/api/')).toBe(true);
    }
  });

  it('renvoient la date et les heures avec un changement de statut, que le backend exige', () => {
    TestBed.inject(BookingApi).changeStatus(fakeBooking(), 'CONFIRMED').subscribe();
    const { request } = http.expectOne(`${API.bookings}/1`);
    expect(request.method).toBe('PUT');
    expect(request.body).toEqual({
      bookingDate: '2026-12-30',
      startTime: '09:00:00',
      endTime: '10:00:00',
      status: 'CONFIRMED',
    });
  });

  it('n’envoie plus les en-têtes X-User-Id / X-User-Role au review-service (authentification via JWT)', () => {
    TestBed.inject(ReviewApi).byClient(7).subscribe();
    const { headers } = http.expectOne(`${API.reviews}/client/7`).request;
    expect(headers.has('X-User-Id')).toBe(false);
    expect(headers.has('X-User-Role')).toBe(false);
  });

  it('lisent un 404 « aucun avis » ou « aucune notification » comme une liste vide', () => {
    const results: unknown[] = [];
    const collect = (value: unknown) => results.push(value);
    TestBed.inject(ReviewApi).byProvider(3).subscribe(collect);
    TestBed.inject(ReviewApi).summary(3).subscribe(collect);
    TestBed.inject(NotificationApi).byUser(7).subscribe(collect);
    for (const url of [
      `${API.reviews}/provider/3`,
      `${API.reviews}/provider/3/summary`,
      `${API.notifications}/user/7`,
    ]) {
      http.expectOne(url).flush({ message: 'aucun' }, { status: 404, statusText: '' });
    }
    expect(results).toEqual([[], null, []]);
  });

  it('laissent passer les autres erreurs', () => {
    let status = 0;
    TestBed.inject(ReviewApi)
      .byProvider(3)
      .subscribe({ error: (error: { status: number }) => (status = error.status) });
    http.expectOne(`${API.reviews}/provider/3`).flush({}, { status: 503, statusText: '' });
    expect(status).toBe(503);
  });
});
