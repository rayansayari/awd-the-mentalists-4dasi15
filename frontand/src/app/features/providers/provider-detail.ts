import { ChangeDetectionStrategy, Component, computed, effect, inject, input, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { CatalogueApi } from '../../core/services/catalogue-api';
import { ProviderApi } from '../../core/services/provider-api';
import { ReviewApi } from '../../core/services/review-api';
import { loader } from '../../core/utils/loader';
import { Avatar } from '../../shared/components/avatar';
import { Icon } from '../../shared/components/icon';
import { PageHeader } from '../../shared/components/page-header';
import { Stars } from '../../shared/components/stars';
import { ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { experienceLabel } from '../../shared/labels';
import { DurationPipe, MoneyPipe } from '../../shared/pipes/format.pipes';
import { ReviewItem } from '../reviews/review-item';
import { offers } from './provider-match';
import { WeeklyHours } from './weekly-hours';

@Component({
  selector: 'app-provider-detail',
  imports: [
    RouterLink,
    PageHeader,
    Avatar,
    Icon,
    Stars,
    StatusBadge,
    Skeleton,
    ErrorState,
    WeeklyHours,
    ReviewItem,
    MoneyPipe,
    DurationPipe,
  ],
  templateUrl: './provider-detail.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProviderDetail {
  readonly id = input.required<string>();

  private readonly providers = inject(ProviderApi);
  private readonly catalogue = inject(CatalogueApi);
  private readonly reviewApi = inject(ReviewApi);
  protected readonly experienceLabel = experienceLabel;

  protected readonly page = loader(
    () =>
      forkJoin({
        profile: this.providers.publicProfile(Number(this.id())),
        info: this.providers.bookingInfo(Number(this.id())),
        services: this.catalogue.services(),
        categories: this.catalogue.categories(),
      }),
    { auto: false },
  );
  protected readonly reviews = loader(
    () =>
      forkJoin({
        list: this.reviewApi.byProvider(Number(this.id())),
        summary: this.reviewApi.summary(Number(this.id())),
      }),
    { auto: false },
  );
  protected readonly services = computed(() => {
    const data = this.page.data();
    if (!data) {
      return [];
    }
    const categories = new Map(data.categories.map((category) => [category.id, category.name]));
    return data.services.filter((service) =>
      offers(data.profile, service.name, categories.get(service.categoryId) ?? ''),
    );
  });

  constructor() {
    effect(() => {
      this.id();
      untracked(() => {
        this.page.reset();
        this.reviews.reset();
      });
    });
  }

  protected average(value: number | null): string {
    return (value ?? 0).toLocaleString('fr-FR', { maximumFractionDigits: 1 });
  }
}
