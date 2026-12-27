import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, catchError, forkJoin, map, of } from 'rxjs';
import { BookingStatus } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { BookingApi } from '../../core/services/booking-api';
import { CatalogueApi } from '../../core/services/catalogue-api';
import { PaymentApi } from '../../core/services/payment-api';
import { ProviderApi } from '../../core/services/provider-api';
import { UserApi } from '../../core/services/user-api';
import { loader } from '../../core/utils/loader';
import { countBy, groupByMonth } from '../../core/utils/stats';
import { Chart } from '../../shared/components/chart';
import { Icon } from '../../shared/components/icon';
import { PageHeader } from '../../shared/components/page-header';
import { StatTile } from '../../shared/components/stat-tile';
import { Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { BOOKING_STATUS } from '../../shared/labels';
import { DayPipe, HourPipe, MoneyPipe, formatMoney } from '../../shared/pipes/format.pipes';
import { providerName, serviceName } from '../bookings/booking-rules';
import { fullName } from '../providers/provider-admin';

const DOWN = 'Indisponible';

@Component({
  selector: 'app-admin-dashboard',
  imports: [RouterLink, PageHeader, StatTile, Chart, Icon, StatusBadge, Skeleton, DayPipe, HourPipe, MoneyPipe],
  templateUrl: './admin-dashboard.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminDashboard {
  private readonly users = inject(UserApi);
  private readonly providers = inject(ProviderApi);
  private readonly catalogue = inject(CatalogueApi);
  private readonly bookings = inject(BookingApi);
  private readonly payments = inject(PaymentApi);
  protected readonly auth = inject(AuthService);
  protected readonly serviceName = serviceName;
  protected readonly providerName = providerName;
  protected readonly fullName = fullName;
  protected readonly money = formatMoney;

  /** Chaque microservice est lu séparément : `null` signifie qu'il n'a pas répondu. */
  protected readonly data = loader(() =>
    forkJoin({
      users: orNull(this.users.list()),
      providers: orNull(this.providers.list()),
      services: orNull(this.catalogue.services({ includeUnavailable: true })),
      bookings: orNull(this.bookings.list()),
      payments: orNull(this.payments.list()),
    }),
  );

  protected readonly view = computed(() => {
    const data = this.data.data();
    if (!data) {
      return null;
    }
    const { users, providers, services, bookings, payments } = data;
    const settled = payments?.filter((payment) => payment.status === 'SUCCEEDED') ?? null;
    const statuses: BookingStatus[] = ['PENDING', 'CONFIRMED', 'COMPLETED', 'CANCELLED'];
    return {
      down: [
        users ? '' : 'utilisateurs',
        providers ? '' : 'prestataires',
        services ? '' : 'catalogue',
        bookings ? '' : 'réservations',
        payments ? '' : 'paiements',
      ].filter(Boolean),
      users: users?.length ?? DOWN,
      clients: users ? `dont ${users.filter((user) => user.role === 'CLIENT').length} clients` : '',
      active: providers?.filter((provider) => provider.status === 'ACTIVE').length ?? DOWN,
      pending: providers?.filter((provider) => provider.status === 'PENDING') ?? [],
      bookings: bookings?.length ?? DOWN,
      waiting: bookings ? `${bookings.filter((booking) => booking.status === 'PENDING').length} en attente` : '',
      income: settled ? formatMoney(settled.reduce((total, payment) => total + payment.amount, 0)) : DOWN,
      failed: payments ? `${payments.filter((payment) => payment.status === 'FAILED').length} en échec` : '',
      services: services?.length ?? DOWN,
      latest: [...(bookings ?? [])].sort((a, b) => b.id - a.id).slice(0, 6),
      incomeByMonth: groupByMonth(settled ?? [], (payment) => payment.createdAt, (payment) => payment.amount),
      byStatus: statuses.map((status) => ({
        label: BOOKING_STATUS[status].text,
        value: (bookings ?? []).filter((booking) => booking.status === status).length,
      })),
      byService: countBy(bookings ?? [], serviceName),
    };
  });
}

function orNull<T>(request: Observable<T>): Observable<T | null> {
  return request.pipe(
    map((value): T | null => value),
    catchError(() => of(null)),
  );
}
