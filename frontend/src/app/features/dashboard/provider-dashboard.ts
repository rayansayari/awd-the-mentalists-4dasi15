import { ChangeDetectionStrategy, Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { Booking, RatingSummary } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { BookingApi } from '../../core/services/booking-api';
import { MyProvider } from '../../core/services/my-provider';
import { ReviewApi } from '../../core/services/review-api';
import { toIsoDate } from '../../core/utils/date';
import { loader } from '../../core/utils/loader';
import { countBy, groupByMonth } from '../../core/utils/stats';
import { Chart } from '../../shared/components/chart';
import { Icon } from '../../shared/components/icon';
import { PageHeader } from '../../shared/components/page-header';
import { StatTile } from '../../shared/components/stat-tile';
import { ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { DayPipe, HourPipe, MoneyPipe, formatMoney } from '../../shared/pipes/format.pipes';
import { BookingActions } from '../bookings/booking-actions';
import { byDateAsc, isEditable, isUpcoming, serviceName } from '../bookings/booking-rules';
import { ProviderGate } from '../providers/provider-gate';

@Component({
  selector: 'app-provider-dashboard',
  imports: [RouterLink, PageHeader, ProviderGate, StatTile, Chart, Icon, StatusBadge, ErrorState, Skeleton, DayPipe, HourPipe, MoneyPipe],
  templateUrl: './provider-dashboard.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProviderDashboard {
  private readonly bookings = inject(BookingApi);
  private readonly reviews = inject(ReviewApi);
  private readonly actions = inject(BookingActions);
  protected readonly auth = inject(AuthService);
  protected readonly mine = inject(MyProvider);
  protected readonly serviceName = serviceName;
  protected readonly money = formatMoney;
  protected readonly busyId = signal<number | null>(null);

  protected readonly data = loader(
    () => {
      const id = this.mine.profile()!.id;
      return forkJoin({
        bookings: this.bookings.byProvider(id),
        rating: this.reviews.summary(id).pipe(catchError(() => of<RatingSummary | null>(null))),
      });
    },
    { auto: false },
  );
  protected readonly view = computed(() => {
    const data = this.data.data();
    if (!data) {
      return null;
    }
    const { bookings, rating } = data;
    const today = toIsoDate(new Date());
    const month = today.slice(0, 7);
    const done = bookings.filter((booking) => booking.status === 'COMPLETED');
    return {
      requests: bookings.filter((booking) => booking.status === 'PENDING' && isEditable(booking)).sort(byDateAsc),
      next: bookings.filter((booking) => booking.status === 'CONFIRMED' && isUpcoming(booking)).sort(byDateAsc).slice(0, 5),
      toClose: bookings.filter((booking) => booking.status === 'CONFIRMED' && !isUpcoming(booking)).sort(byDateAsc),
      today: bookings.filter((booking) => booking.bookingDate === today && booking.status === 'CONFIRMED').length,
      doneThisMonth: done.filter((booking) => booking.bookingDate.startsWith(month)),
      rating,
      byMonth: groupByMonth(done, (booking) => booking.bookingDate),
      byService: countBy(
        bookings.filter((booking) => booking.status !== 'CANCELLED'),
        serviceName,
      ),
    };
  });
  protected readonly monthTotal = computed(() =>
    (this.view()?.doneThisMonth ?? []).reduce((total, booking) => total + booking.totalPrice, 0),
  );

  constructor() {
    effect(() => {
      if (this.mine.profile()?.id) {
        untracked(() => this.data.load());
      }
    });
  }

  protected average(summary: RatingSummary | null): string {
    return summary?.ratingCount
      ? `${(summary.averageRating ?? 0).toLocaleString('fr-FR', { maximumFractionDigits: 1 })} / 5`
      : '–';
  }

  protected async act(action: 'accept' | 'refuse' | 'complete', booking: Booking): Promise<void> {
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
}
