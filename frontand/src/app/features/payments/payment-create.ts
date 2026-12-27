import { ChangeDetectionStrategy, Component, DestroyRef, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { EMPTY, catchError, forkJoin, switchMap, take, takeWhile, timer } from 'rxjs';
import { Booking, Payment, PaymentMethod } from '../../core/models';
import { BookingApi } from '../../core/services/booking-api';
import { NotificationCenter } from '../../core/services/notification-center';
import { PaymentApi } from '../../core/services/payment-api';
import { ApiError, toApiError } from '../../core/utils/api-error';
import { loader } from '../../core/utils/loader';
import { Icon, IconName } from '../../shared/components/icon';
import { PageHeader } from '../../shared/components/page-header';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { PAYMENT_METHOD } from '../../shared/labels';
import { DayPipe, HourPipe, MoneyPipe } from '../../shared/pipes/format.pipes';
import { canPay, providerName, serviceName } from '../bookings/booking-rules';

const CURRENCY = 'TND';
const POLL_MS = 1500;
const POLL_MAX = 12;

/**
 * Paiement d'une réservation. Le résultat affiché est toujours celui du backend : le paiement
 * vient de la réponse, puis la réservation est relue jusqu'à ce que RabbitMQ l'ait confirmée.
 */
@Component({
  selector: 'app-payment-create',
  imports: [RouterLink, PageHeader, Icon, StatusBadge, Skeleton, ErrorState, EmptyState, MoneyPipe, DayPipe, HourPipe],
  templateUrl: './payment-create.html',
  styleUrl: './payment-create.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PaymentCreate {
  readonly id = input.required<string>();

  private readonly bookings = inject(BookingApi);
  private readonly payments = inject(PaymentApi);
  private readonly notifications = inject(NotificationCenter);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly page = loader(
    () =>
      forkJoin({
        booking: this.bookings.get(Number(this.id())),
        payment: this.payments.byBooking(Number(this.id())),
      }),
    { auto: false },
  );
  protected readonly payable = computed(() => {
    const data = this.page.data();
    return !!data && canPay(data.booking, data.payment);
  });
  protected readonly methods: { value: PaymentMethod; label: string; icon: IconName }[] = [
    { value: 'CARD', label: PAYMENT_METHOD.CARD, icon: 'credit-card' },
    { value: 'BANK_TRANSFER', label: PAYMENT_METHOD.BANK_TRANSFER, icon: 'wallet' },
  ];
  protected readonly method = signal<PaymentMethod>('CARD');
  protected readonly busy = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly paid = signal<Payment | null>(null);
  protected readonly stillWaiting = signal(false);
  /** Vrai pendant que le backend répercute le paiement, accepté ou refusé, sur la réservation. */
  protected readonly updating = signal(false);
  protected readonly serviceName = serviceName;
  protected readonly providerName = providerName;

  /** Gardée tant que l'issue est inconnue (coupure réseau) : rejouer la demande ne paie pas deux fois. */
  private idempotencyKey = crypto.randomUUID();

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.page.reset());
    });
  }

  protected pay(): void {
    const booking = this.page.data()?.booking;
    if (!booking || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.payments
      .pay({
        bookingId: booking.id,
        clientId: booking.clientId,
        providerId: booking.providerId,
        amount: booking.totalPrice,
        currency: CURRENCY,
        method: this.method(),
        idempotencyKey: this.idempotencyKey,
      })
      .subscribe({
        next: (payment) => {
          this.busy.set(false);
          this.paid.set(payment);
          this.followBooking((booking) => booking.status !== 'PENDING');
        },
        error: (error: unknown) => {
          const failure = toApiError(error);
          this.busy.set(false);
          this.error.set(failure);
          if (failure.status >= 400 && failure.status < 500) {
            this.idempotencyKey = crypto.randomUUID();
          }
          if (failure.status === 402) {
            // Le booking-service annule la réservation à la réception de l'événement de refus.
            this.followBooking((booking) => booking.status === 'CANCELLED');
          } else if (failure.status === 409) {
            this.page.load();
          }
        },
      });
  }

  /** Relit la réservation jusqu'à ce que l'événement RabbitMQ du paiement l'ait mise à jour. */
  private followBooking(settled: (booking: Booking) => boolean): void {
    this.stillWaiting.set(false);
    this.updating.set(true);
    const id = Number(this.id());
    timer(0, POLL_MS)
      .pipe(
        take(POLL_MAX),
        // Une lecture ratée n'arrête pas l'attente : la suivante réessaie.
        switchMap(() => this.bookings.get(id).pipe(catchError(() => EMPTY))),
        takeWhile((booking) => !settled(booking), true),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (booking) => this.page.update((data) => ({ ...data, booking })),
        complete: () => {
          this.updating.set(false);
          const booking = this.page.data()?.booking;
          this.stillWaiting.set(!!booking && !settled(booking));
          this.notifications.load().subscribe({ error: () => undefined });
        },
      });
  }
}
