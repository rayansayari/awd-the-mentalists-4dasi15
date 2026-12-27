import { ChangeDetectionStrategy, Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { BookingApi } from '../../core/services/booking-api';
import { MyProvider } from '../../core/services/my-provider';
import { addDays, parseIsoDate, startOfWeek, toIsoDate } from '../../core/utils/date';
import { loader } from '../../core/utils/loader';
import { Icon } from '../../shared/components/icon';
import { PageHeader } from '../../shared/components/page-header';
import { ErrorState, Skeleton } from '../../shared/components/states';
import { BOOKING_STATUS } from '../../shared/labels';
import { HourPipe } from '../../shared/pipes/format.pipes';
import { ProviderGate } from '../providers/provider-gate';
import { byDateAsc, serviceName } from './booking-rules';

const DAY = new Intl.DateTimeFormat('fr-FR', { weekday: 'long' });
const DATE = new Intl.DateTimeFormat('fr-FR', { day: 'numeric', month: 'long' });

/** Semaine du prestataire. Le backend exclut déjà les réservations annulées. */
@Component({
  selector: 'app-planning',
  imports: [RouterLink, PageHeader, Icon, ErrorState, Skeleton, ProviderGate, HourPipe],
  templateUrl: './planning.html',
  styleUrl: './planning.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Planning {
  private readonly api = inject(BookingApi);
  private readonly mine = inject(MyProvider);

  protected readonly bookings = loader(() => this.api.providerPlanning(this.mine.profile()!.id), { auto: false });
  protected readonly serviceName = serviceName;
  protected readonly statusText = BOOKING_STATUS;
  protected readonly today = toIsoDate(new Date());
  protected readonly monday = signal(toIsoDate(startOfWeek(new Date())));
  protected readonly range = computed(() => {
    const monday = parseIsoDate(this.monday());
    return `${DATE.format(monday)} au ${DATE.format(addDays(monday, 6))} ${addDays(monday, 6).getFullYear()}`;
  });
  protected readonly week = computed(() => {
    const monday = parseIsoDate(this.monday());
    const bookings = [...(this.bookings.data() ?? [])].sort(byDateAsc);
    return Array.from({ length: 7 }, (_, index) => {
      const day = addDays(monday, index);
      const date = toIsoDate(day);
      return {
        date,
        name: DAY.format(day),
        label: DATE.format(day),
        bookings: bookings.filter((booking) => booking.bookingDate === date),
      };
    });
  });
  protected readonly isEmpty = computed(() => this.week().every((day) => !day.bookings.length));

  constructor() {
    effect(() => {
      if (this.mine.profile()) {
        untracked(() => this.bookings.load());
      }
    });
  }

  protected move(weeks: number): void {
    this.monday.set(
      weeks === 0
        ? toIsoDate(startOfWeek(new Date()))
        : toIsoDate(addDays(parseIsoDate(this.monday()), weeks * 7)),
    );
  }
}
