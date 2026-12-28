import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { EMPTY, catchError, map, of, switchMap, takeWhile, timer } from 'rxjs';
import { Booking } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { BookingApi } from '../../core/services/booking-api';
import { PaymentApi } from '../../core/services/payment-api';
import { ProviderApi } from '../../core/services/provider-api';
import { ToastService } from '../../core/services/toast.service';
import { UserApi } from '../../core/services/user-api';
import { ApiError, toApiError } from '../../core/utils/api-error';
import { timeToMinutes } from '../../core/utils/date';
import { loader } from '../../core/utils/loader';
import { TimeSlot } from '../../core/utils/slots';
import { Icon } from '../../shared/components/icon';
import { Modal } from '../../shared/components/modal';
import { PageHeader } from '../../shared/components/page-header';
import { ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { BOOKING_STATUS } from '../../shared/labels';
import { DayPipe, HourPipe, MoneyPipe } from '../../shared/pipes/format.pipes';
import { BookingReview } from '../reviews/booking-review';
import { BookingActions } from './booking-actions';
import { canPay, isEditable, isOpen, providerName, serviceName } from './booking-rules';
import { SlotPicker } from './slot-picker';

@Component({
  selector: 'app-booking-detail',
  imports: [
    RouterLink,
    PageHeader,
    Icon,
    StatusBadge,
    Skeleton,
    ErrorState,
    Modal,
    SlotPicker,
    BookingReview,
    DayPipe,
    HourPipe,
    MoneyPipe,
  ],
  templateUrl: './booking-detail.html',
  styleUrl: './booking-detail.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BookingDetail {
  readonly id = input.required<string>();

  private readonly api = inject(BookingApi);
  private readonly payments = inject(PaymentApi);
  private readonly providers = inject(ProviderApi);
  private readonly users = inject(UserApi);
  private readonly auth = inject(AuthService);
  private readonly actions = inject(BookingActions);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly role = this.auth.role();
  protected readonly root = this.auth.homeUrl();
  protected readonly serviceName = serviceName;
  protected readonly providerName = providerName;
  protected readonly statusText = BOOKING_STATUS;

  protected readonly booking = loader(() => this.api.get(Number(this.id())), { auto: false });
  protected readonly payment = loader(() => this.payments.byBooking(Number(this.id())), { auto: false });
  /** Nom du client : l'ADMIN seul peut le lire. */
  protected readonly client = loader(
    () => {
      const clientId = this.booking.data()!.clientId;
      const fallback = `Client n° ${clientId}`;
      return this.role === 'ADMIN'
        ? this.users.list().pipe(
            map((users) => users.find((user) => user.id === clientId)),
            map((user) => (user ? `${user.name} ${user.lastname}` : fallback)),
            catchError(() => of(fallback)),
          )
        : of(fallback);
    },
    { auto: false },
  );

  protected readonly busy = signal(false);
  protected readonly refunding = signal(false);
  protected readonly can = computed(() => {
    const booking = this.booking.data();
    if (!booking) {
      return null;
    }
    const manages = this.role !== 'CLIENT';
    return {
      accept: manages && booking.status === 'PENDING' && isEditable(booking),
      refuse: this.role === 'PROVIDER' && booking.status === 'PENDING',
      complete: manages && booking.status === 'CONFIRMED',
      move: isEditable(booking),
      cancel: isOpen(booking.status) && !(this.role === 'PROVIDER' && booking.status === 'PENDING'),
      pay:
        this.role === 'CLIENT' &&
        !this.payment.loading() &&
        !this.payment.error() &&
        canPay(booking, this.payment.data()),
      late: manages && booking.status === 'PENDING' && !isEditable(booking),
    };
  });
  protected readonly history = computed(() =>
    [...(this.booking.data()?.history ?? [])].sort((a, b) => a.changedAt.localeCompare(b.changedAt) || a.id - b.id),
  );

  // --- Changement de créneau ---
  protected readonly moving = signal(false);
  protected readonly info = loader(() => this.providers.bookingInfo(this.booking.data()!.providerId), { auto: false });
  protected readonly newDate = signal('');
  protected readonly newSlot = signal<TimeSlot | null>(null);
  protected readonly moveError = signal<ApiError | null>(null);
  protected readonly duration = computed(() => {
    const booking = this.booking.data();
    return booking ? timeToMinutes(booking.endTime) - timeToMinutes(booking.startTime) : 0;
  });

  constructor() {
    effect(() => {
      this.id();
      untracked(() => {
        this.booking.reset();
        this.payment.reset();
      });
    });
    const clientId = computed(() => this.booking.data()?.clientId);
    effect(() => {
      if (clientId() !== undefined && this.role !== 'CLIENT') {
        untracked(() => this.client.reset());
      }
    });
  }

  protected async act(action: 'accept' | 'refuse' | 'cancel' | 'complete', booking: Booking): Promise<void> {
    this.busy.set(true);
    const updated = await this.actions[action](booking);
    this.busy.set(false);
    if (updated) {
      this.booking.set(updated);
      if (updated.status === 'CANCELLED' && this.payment.data()?.status === 'SUCCEEDED') {
        this.followRefund(updated.id);
      }
    }
  }

  /**
   * Le payment-service rembourse à la réception de l'événement RabbitMQ d'annulation, donc un
   * instant plus tard : on relit le paiement jusqu'au remboursement, dix secondes au plus.
   */
  private followRefund(bookingId: number): void {
    this.refunding.set(true);
    timer(500, 1000)
      .pipe(
        takeWhile((attempt) => attempt < 10),
        switchMap(() => this.payments.byBooking(bookingId).pipe(catchError(() => EMPTY))),
        takeWhile((payment) => payment?.status === 'SUCCEEDED', true),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (payment) => this.payment.set(payment),
        complete: () => this.refunding.set(false),
      });
  }

  protected openMove(): void {
    this.newDate.set('');
    this.newSlot.set(null);
    this.moveError.set(null);
    this.moving.set(true);
    this.info.load();
  }

  protected move(): void {
    const slot = this.newSlot();
    const booking = this.booking.data();
    if (!slot || !booking || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.moveError.set(null);
    this.api
      .update(booking.id, { bookingDate: this.newDate(), startTime: slot.start, endTime: slot.end })
      .subscribe({
        next: (updated) => {
          this.busy.set(false);
          this.moving.set(false);
          this.booking.set(updated);
          this.toast.success('Le créneau a été changé.');
        },
        error: (error: unknown) => {
          this.busy.set(false);
          this.moveError.set(toApiError(error));
        },
      });
  }
}
