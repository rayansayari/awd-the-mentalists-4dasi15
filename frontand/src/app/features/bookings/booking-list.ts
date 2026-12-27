import { NgTemplateOutlet } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, catchError, forkJoin, map, of } from 'rxjs';
import { Booking, BookingStatus, Payment, User } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { BookingApi } from '../../core/services/booking-api';
import { MyProvider } from '../../core/services/my-provider';
import { PaymentApi } from '../../core/services/payment-api';
import { UserApi } from '../../core/services/user-api';
import { loader } from '../../core/utils/loader';
import { Icon } from '../../shared/components/icon';
import { PageHeader } from '../../shared/components/page-header';
import { Pager, pageOf } from '../../shared/components/pager';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { DayPipe, HourPipe, MoneyPipe } from '../../shared/pipes/format.pipes';
import { ProviderGate } from '../providers/provider-gate';
import { normalize } from '../services/service-list';
import { BookingActions } from './booking-actions';
import { canPay, isEditable, providerName, serviceName } from './booking-rules';

interface Row {
  booking: Booking;
  service: string;
  provider: string;
  client: string;
}

const TABS: { value: BookingStatus | null; label: string }[] = [
  { value: null, label: 'Toutes' },
  { value: 'PENDING', label: 'En attente' },
  { value: 'CONFIRMED', label: 'Confirmées' },
  { value: 'COMPLETED', label: 'Terminées' },
  { value: 'CANCELLED', label: 'Annulées' },
];

/** Liste des réservations, commune aux trois rôles : seuls la source et les actions changent. */
@Component({
  selector: 'app-booking-list',
  imports: [NgTemplateOutlet, RouterLink, PageHeader, Icon, StatusBadge, Skeleton, ErrorState, EmptyState, Pager, ProviderGate, DayPipe, HourPipe, MoneyPipe],
  templateUrl: './booking-list.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BookingList {
  private readonly bookings = inject(BookingApi);
  private readonly payments = inject(PaymentApi);
  private readonly users = inject(UserApi);
  private readonly auth = inject(AuthService);
  private readonly mine = inject(MyProvider);
  private readonly actions = inject(BookingActions);

  protected readonly role = this.auth.role();
  protected readonly root = this.auth.homeUrl();
  protected readonly title = this.role === 'CLIENT' ? 'Mes réservations' : 'Réservations';
  protected readonly tabs = TABS;
  protected readonly tab = signal<BookingStatus | null>(null);
  protected readonly query = signal('');
  protected readonly page = signal(0);
  protected readonly busyId = signal<number | null>(null);

  protected readonly data = loader(() => this.source(), { auto: false });

  private readonly rows = computed<Row[]>(() => {
    const data = this.data.data();
    if (!data) {
      return [];
    }
    const users = new Map(data.users.map((user) => [user.id, `${user.name} ${user.lastname}`]));
    return data.bookings
      .map((booking) => ({
        booking,
        service: serviceName(booking),
        provider: providerName(booking),
        client: users.get(booking.clientId) ?? `Client n° ${booking.clientId}`,
      }))
      .sort((a, b) => b.booking.id - a.booking.id);
  });
  protected readonly counts = computed(() => {
    const counts = new Map<BookingStatus | null, number>([[null, this.rows().length]]);
    for (const { booking } of this.rows()) {
      counts.set(booking.status, (counts.get(booking.status) ?? 0) + 1);
    }
    return counts;
  });
  protected readonly results = computed(() => {
    const text = normalize(this.query());
    return this.rows().filter(
      (row) =>
        (this.tab() === null || row.booking.status === this.tab()) &&
        (!text || normalize(`${row.service} ${row.provider} ${row.client} ${row.booking.id}`).includes(text)),
    );
  });
  protected readonly visible = computed(() => pageOf(this.results(), this.page()));

  constructor() {
    effect(() => {
      const waiting = this.role === 'PROVIDER' && !this.mine.profile();
      if (!waiting) {
        untracked(() => this.data.load());
      }
    });
    effect(() => {
      this.results();
      this.page.set(0);
    });
  }

  protected payable(booking: Booking): boolean {
    const data = this.data.data();
    return (
      this.role === 'CLIENT' &&
      !!data?.payments &&
      canPay(booking, data.payments.find((payment) => payment.bookingId === booking.id))
    );
  }

  protected acceptable(booking: Booking): boolean {
    return this.role === 'PROVIDER' && booking.status === 'PENDING' && isEditable(booking);
  }

  protected refusable(booking: Booking): boolean {
    return this.role === 'PROVIDER' && booking.status === 'PENDING';
  }

  protected async act(action: 'accept' | 'refuse', booking: Booking): Promise<void> {
    this.busyId.set(booking.id);
    const updated = await this.actions[action](booking);
    this.busyId.set(null);
    if (updated) {
      this.data.update((data) => ({
        ...data,
        bookings: data.bookings.map((item) => (item.id === updated.id ? updated : item)),
      }));
    }
  }

  private source(): Observable<{ bookings: Booking[]; payments: Payment[] | null; users: User[] }> {
    const none = of<User[]>([]);
    if (this.role === 'ADMIN') {
      return forkJoin({
        bookings: this.bookings.list(),
        payments: of(null),
        // Sans la liste des utilisateurs, les réservations restent lisibles (« Client n° 12 »).
        users: this.users.list().pipe(catchError(() => none)),
      });
    }
    if (this.role === 'PROVIDER') {
      return this.bookings
        .byProvider(this.mine.profile()!.id)
        .pipe(map((bookings) => ({ bookings, payments: null, users: [] })));
    }
    const clientId = this.auth.userId();
    return forkJoin({
      bookings: this.bookings.byClient(clientId),
      // Sans les paiements, la liste reste utilisable : seul le bouton « Payer » disparaît.
      payments: this.payments.byClient(clientId).pipe(catchError(() => of(null))),
      users: none,
    });
  }
}
