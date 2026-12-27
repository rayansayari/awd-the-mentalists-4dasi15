import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { catchError, forkJoin, of } from 'rxjs';
import { Payment, Review } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { BookingApi } from '../../core/services/booking-api';
import { PaymentApi } from '../../core/services/payment-api';
import { ReviewApi } from '../../core/services/review-api';
import { loader } from '../../core/utils/loader';
import { groupByMonth } from '../../core/utils/stats';
import { Chart } from '../../shared/components/chart';
import { PageHeader } from '../../shared/components/page-header';
import { StatTile } from '../../shared/components/stat-tile';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { DayPipe, HourPipe, MoneyPipe, formatMoney } from '../../shared/pipes/format.pipes';
import { byDateAsc, canPay, isUpcoming, providerName, serviceName } from '../bookings/booking-rules';

@Component({
  selector: 'app-client-dashboard',
  imports: [RouterLink, PageHeader, StatTile, Chart, StatusBadge, EmptyState, ErrorState, Skeleton, DayPipe, HourPipe, MoneyPipe],
  templateUrl: './client-dashboard.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClientDashboard {
  private readonly bookings = inject(BookingApi);
  private readonly payments = inject(PaymentApi);
  private readonly reviews = inject(ReviewApi);
  protected readonly auth = inject(AuthService);
  protected readonly serviceName = serviceName;
  protected readonly providerName = providerName;
  protected readonly money = formatMoney;

  /** Un service en panne ne bloque pas le tableau de bord : sa partie est signalée comme indisponible. */
  protected readonly data = loader(() => {
    const id = this.auth.userId();
    return forkJoin({
      bookings: this.bookings.byClient(id),
      payments: this.payments.byClient(id).pipe(catchError(() => of<Payment[] | null>(null))),
      reviews: this.reviews.byClient(id).pipe(catchError(() => of<Review[] | null>(null))),
    });
  });

  protected readonly view = computed(() => {
    const data = this.data.data();
    if (!data) {
      return null;
    }
    const { bookings, payments, reviews } = data;
    const paidBy = new Map(payments?.map((payment) => [payment.bookingId, payment]));
    const reviewed = new Set(reviews?.map((review) => review.bookingId));
    const upcoming = bookings.filter((booking) => isUpcoming(booking)).sort(byDateAsc);
    const settled = payments?.filter((payment) => payment.status === 'SUCCEEDED') ?? null;
    return {
      total: bookings.length,
      next: upcoming.slice(0, 4),
      upcoming: upcoming.length,
      waiting: bookings.filter((booking) => booking.status === 'PENDING').length,
      toPay: payments ? bookings.filter((booking) => canPay(booking, paidBy.get(booking.id))).sort(byDateAsc) : [],
      toReview: reviews
        ? bookings.filter((booking) => booking.status === 'COMPLETED' && !reviewed.has(booking.id))
        : [],
      done: bookings.filter((booking) => booking.status === 'COMPLETED').length,
      spent: settled ? settled.reduce((total, payment) => total + payment.amount, 0) : null,
      spentByMonth: groupByMonth(settled ?? [], (payment) => payment.createdAt, (payment) => payment.amount),
      paymentsDown: payments === null,
    };
  });
}
