import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { API } from '../../core/services/api-base';
import { SESSION_KEY } from '../../core/services/token-storage';
import { fakeAuth, fakeBooking, fakePayment } from '../../testing/fixtures';
import { PaymentCreate } from './payment-create';

const settle = (ms = 0) => new Promise((resolve) => setTimeout(resolve, ms));

describe('page de paiement', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<PaymentCreate>;
  const text = () => (fixture.nativeElement as HTMLElement).textContent!.replace(/\s+/g, ' ');

  beforeEach(async () => {
    localStorage.clear();
    sessionStorage.setItem(SESSION_KEY, JSON.stringify(fakeAuth('CLIENT')));
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([{ path: '**', children: [] }])],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(PaymentCreate);
    fixture.componentRef.setInput('id', '1');
    fixture.detectChanges();
    http.expectOne(`${API.bookings}/1`).flush(fakeBooking());
    http.expectOne(`${API.payments}/booking/1`).flush({}, { status: 404, statusText: '' });
    await fixture.whenStable();
    (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>('button.pay')!.click();
    await settle();
    fixture.detectChanges();
  });

  it("n'annonce rien avant la réponse du backend", () => {
    expect(text()).toContain('Paiement en cours');
    expect(text()).not.toContain('Paiement accepté');
    const { body } = http.expectOne(API.payments).request;
    expect(body).toMatchObject({ bookingId: 1, clientId: 7, providerId: 3, amount: 80 });
    expect(body.idempotencyKey).toBeTruthy();
  });

  it("annonce la confirmation seulement quand la réservation l'est", async () => {
    http.expectOne(API.payments).flush(fakePayment());
    await settle(5);
    fixture.detectChanges();
    expect(text()).toContain('Paiement accepté');
    expect(text()).not.toContain('Votre réservation est confirmée');
    http.expectOne(`${API.bookings}/1`).flush(fakeBooking({ status: 'CONFIRMED' }));
    fixture.detectChanges();
    expect(text()).toContain('Votre réservation est confirmée');
  });

  it("après un refus, suit l'annulation et ne propose plus de payer", async () => {
    http.expectOne(API.payments).flush({ message: 'Montant trop élevé' }, { status: 402, statusText: '' });
    await settle(5);
    fixture.detectChanges();
    expect(text()).toContain('Montant trop élevé');
    http.expectOne(`${API.bookings}/1`).flush(fakeBooking({ status: 'CANCELLED' }));
    fixture.detectChanges();
    expect(text()).toContain('La réservation est annulée');
    expect((fixture.nativeElement as HTMLElement).querySelector('button.pay')).toBeNull();
  });
});
