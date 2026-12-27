import { ChangeDetectionStrategy, Component, computed, effect, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, catchError, forkJoin, of } from 'rxjs';
import { Booking, Payment, PaymentStatus, User } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { BookingApi } from '../../core/services/booking-api';
import { PaymentApi } from '../../core/services/payment-api';
import { UserApi } from '../../core/services/user-api';
import { loader } from '../../core/utils/loader';
import { PageHeader } from '../../shared/components/page-header';
import { Pager, pageOf } from '../../shared/components/pager';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { PAYMENT_METHOD } from '../../shared/labels';
import { DayPipe, MoneyPipe } from '../../shared/pipes/format.pipes';
import { serviceName } from '../bookings/booking-rules';

const TABS: { value: PaymentStatus | null; label: string }[] = [
  { value: null, label: 'Tous' },
  { value: 'SUCCEEDED', label: 'Payés' },
  { value: 'REFUNDED', label: 'Remboursés' },
  { value: 'FAILED', label: 'Refusés' },
  { value: 'PENDING', label: 'En cours' },
];

/** Historique des paiements : ceux du client, ou tous pour l'ADMIN. */
@Component({
  selector: 'app-payment-list',
  imports: [RouterLink, PageHeader, Pager, EmptyState, ErrorState, Skeleton, StatusBadge, DayPipe, MoneyPipe],
  templateUrl: './payment-list.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PaymentList {
  private readonly api = inject(PaymentApi);
  private readonly bookings = inject(BookingApi);
  private readonly users = inject(UserApi);
  private readonly auth = inject(AuthService);

  protected readonly isAdmin = this.auth.role() === 'ADMIN';
  protected readonly root = this.auth.homeUrl();
  protected readonly tabs = TABS;
  protected readonly methods = PAYMENT_METHOD;
  protected readonly tab = signal<PaymentStatus | null>(null);
  protected readonly page = signal(0);

  protected readonly data = loader(() => this.source());
  private readonly rows = computed(() => {
    const data = this.data.data();
    const services = new Map(data?.bookings.map((booking) => [booking.id, serviceName(booking)]));
    const clients = new Map(data?.users.map((user) => [user.id, `${user.name} ${user.lastname}`]));
    return [...(data?.payments ?? [])]
      .sort((a, b) => b.id - a.id)
      .map((payment) => ({
        payment,
        service: services.get(payment.bookingId) ?? `Réservation n° ${payment.bookingId}`,
        client: clients.get(payment.clientId) ?? `Client n° ${payment.clientId}`,
      }));
  });
  protected readonly counts = computed(() => {
    const counts = new Map<PaymentStatus | null, number>([[null, this.rows().length]]);
    for (const { payment } of this.rows()) {
      counts.set(payment.status, (counts.get(payment.status) ?? 0) + 1);
    }
    return counts;
  });
  protected readonly results = computed(() =>
    this.rows().filter(({ payment }) => this.tab() === null || payment.status === this.tab()),
  );
  protected readonly visible = computed(() => pageOf(this.results(), this.page()));

  constructor() {
    effect(() => {
      this.results();
      this.page.set(0);
    });
  }

  private source(): Observable<{ payments: Payment[]; bookings: Booking[]; users: User[] }> {
    const id = this.auth.userId();
    // Les noms sont un confort : la liste s'affiche même si ces lectures échouent.
    return forkJoin({
      payments: this.isAdmin ? this.api.list() : this.api.byClient(id),
      bookings: (this.isAdmin ? this.bookings.list() : this.bookings.byClient(id)).pipe(
        catchError(() => of<Booking[]>([])),
      ),
      users: this.isAdmin ? this.users.list().pipe(catchError(() => of<User[]>([]))) : of<User[]>([]),
    });
  }
}
