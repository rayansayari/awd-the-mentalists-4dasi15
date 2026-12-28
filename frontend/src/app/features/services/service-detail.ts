import { ChangeDetectionStrategy, Component, computed, effect, inject, input, untracked } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { CatalogueApi } from '../../core/services/catalogue-api';
import { ProviderApi } from '../../core/services/provider-api';
import { loader } from '../../core/utils/loader';
import { Icon } from '../../shared/components/icon';
import { PageHeader } from '../../shared/components/page-header';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { DurationPipe, MoneyPipe } from '../../shared/pipes/format.pipes';
import { ProviderCard } from '../providers/provider-card';
import { offers } from '../providers/provider-match';

@Component({
  selector: 'app-service-detail',
  imports: [RouterLink, PageHeader, Icon, Skeleton, ErrorState, EmptyState, StatusBadge, ProviderCard, MoneyPipe, DurationPipe],
  templateUrl: './service-detail.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ServiceDetail {
  readonly id = input.required<string>();

  private readonly catalogue = inject(CatalogueApi);
  private readonly providersApi = inject(ProviderApi);
  protected readonly auth = inject(AuthService);
  protected readonly isClient = computed(() => this.auth.role() === 'CLIENT');
  protected readonly base = computed(() => (this.isClient() ? '/client/catalogue' : '/catalogue'));
  protected readonly bookUrl = computed(() => `/client/reserver/${this.id()}`);

  protected readonly service = loader(
    () =>
      forkJoin({
        service: this.catalogue.service(Number(this.id())),
        categories: this.catalogue.categories(),
      }),
    { auto: false },
  );
  /** Le backend demande d'être connecté pour voir les prestataires. */
  protected readonly providers = loader(
    () => (this.auth.isLoggedIn() ? this.providersApi.publicProviders() : of([])),
    { auto: false },
  );

  protected readonly category = computed(() => {
    const data = this.service.data();
    return data?.categories.find((category) => category.id === data.service.categoryId)?.name ?? '';
  });
  protected readonly matching = computed(() => {
    const service = this.service.data()?.service;
    return service
      ? (this.providers.data() ?? []).filter((provider) => offers(provider, service.name, this.category()))
      : [];
  });

  constructor() {
    effect(() => {
      this.id();
      untracked(() => {
        this.service.reset();
        this.providers.load();
      });
    });
  }
}
