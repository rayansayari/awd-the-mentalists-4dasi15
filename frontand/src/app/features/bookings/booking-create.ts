import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { BookingApi } from '../../core/services/booking-api';
import { CatalogueApi } from '../../core/services/catalogue-api';
import { ProviderApi } from '../../core/services/provider-api';
import { ToastService } from '../../core/services/toast.service';
import { ApiError, toApiError } from '../../core/utils/api-error';
import { loader } from '../../core/utils/loader';
import { TimeSlot } from '../../core/utils/slots';
import { Avatar } from '../../shared/components/avatar';
import { PageHeader } from '../../shared/components/page-header';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { DayPipe, DurationPipe, MoneyPipe } from '../../shared/pipes/format.pipes';
import { offers } from '../providers/provider-match';
import { SlotPicker } from './slot-picker';

@Component({
  selector: 'app-booking-create',
  imports: [RouterLink, PageHeader, Avatar, SlotPicker, Skeleton, ErrorState, EmptyState, MoneyPipe, DurationPipe, DayPipe],
  templateUrl: './booking-create.html',
  styleUrl: './booking-create.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BookingCreate {
  readonly serviceId = input.required<string>();
  /** `?prestataire=` : prestataire choisi sur une fiche. */
  readonly prestataire = input<string>();

  private readonly catalogue = inject(CatalogueApi);
  private readonly providersApi = inject(ProviderApi);
  private readonly bookings = inject(BookingApi);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  protected readonly page = loader(
    () =>
      forkJoin({
        service: this.catalogue.service(Number(this.serviceId())),
        categories: this.catalogue.categories(),
        providers: this.providersApi.publicProviders(),
      }),
    { auto: false },
  );
  protected readonly providers = computed(() => {
    const data = this.page.data();
    if (!data) {
      return [];
    }
    const category = data.categories.find((item) => item.id === data.service.categoryId)?.name ?? '';
    return data.providers.filter((provider) => offers(provider, data.service.name, category));
  });

  protected readonly providerId = signal<number | null>(null);
  protected readonly provider = computed(
    () => this.providers().find((provider) => provider.id === this.providerId()) ?? null,
  );
  protected readonly info = loader(() => this.providersApi.bookingInfo(this.providerId()!), { auto: false });
  protected readonly date = signal('');
  protected readonly slot = signal<TimeSlot | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly ready = computed(() => !!(this.provider() && this.date() && this.slot()));

  constructor() {
    effect(() => {
      this.serviceId();
      untracked(() => this.page.reset());
    });
    effect(() => {
      const wanted = Number(this.prestataire());
      if (this.providers().some((provider) => provider.id === wanted)) {
        untracked(() => this.pickProvider(wanted));
      }
    });
  }

  protected pickProvider(id: number): void {
    if (id !== this.providerId()) {
      this.providerId.set(id);
      this.date.set('');
      this.slot.set(null);
      this.error.set(null);
      this.info.reset();
    }
  }

  protected book(): void {
    const slot = this.slot();
    const service = this.page.data()?.service;
    const providerId = this.providerId();
    if (!slot || !service || providerId === null || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    this.bookings
      .create({
        clientId: this.auth.userId(),
        providerId,
        serviceId: service.id,
        bookingDate: this.date(),
        startTime: slot.start,
        endTime: slot.end,
      })
      .subscribe({
        next: (booking) => {
          this.toast.success('Réservation enregistrée. Le prestataire est prévenu.');
          void this.router.navigate(['/client/reservations', booking.id]);
        },
        error: (error: unknown) => {
          const failure = toApiError(error);
          this.busy.set(false);
          this.error.set(failure);
          if (failure.status === 409) {
            this.slot.set(null);
          }
        },
      });
  }
}
