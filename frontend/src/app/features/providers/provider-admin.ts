import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { Provider, ProviderStatus, User } from '../../core/models';
import { ProviderApi } from '../../core/services/provider-api';
import { ToastService } from '../../core/services/toast.service';
import { UserApi } from '../../core/services/user-api';
import { loader } from '../../core/utils/loader';
import { Avatar } from '../../shared/components/avatar';
import { Icon } from '../../shared/components/icon';
import { PageHeader } from '../../shared/components/page-header';
import { Pager, pageOf } from '../../shared/components/pager';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { normalize } from '../services/service-list';
import { ProviderStatusActions } from './provider-status';

const TABS: { value: ProviderStatus | null; label: string }[] = [
  { value: null, label: 'Toutes' },
  { value: 'PENDING', label: 'À activer' },
  { value: 'ACTIVE', label: 'Actives' },
  { value: 'SUSPENDED', label: 'Suspendues' },
];

export const fullName = (provider: Provider): string =>
  [provider.firstName, provider.lastName].filter(Boolean).join(' ') || `Prestataire n° ${provider.id}`;

@Component({
  selector: 'app-provider-admin',
  imports: [RouterLink, PageHeader, Avatar, Icon, Pager, EmptyState, ErrorState, Skeleton, StatusBadge],
  templateUrl: './provider-admin.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProviderAdmin {
  private readonly api = inject(ProviderApi);
  private readonly users = inject(UserApi);
  private readonly actions = inject(ProviderStatusActions);
  private readonly toast = inject(ToastService);

  protected readonly data = loader(() => forkJoin({ providers: this.api.list(), users: this.users.list() }));
  protected readonly tabs = TABS;
  protected readonly tab = signal<ProviderStatus | null>(null);
  protected readonly query = signal('');
  protected readonly page = signal(0);
  protected readonly fullName = fullName;

  protected readonly counts = computed(() => {
    const providers = this.data.data()?.providers ?? [];
    return new Map(TABS.map(({ value }) => [value, providers.filter((item) => !value || item.status === value).length]));
  });
  protected readonly results = computed(() => {
    const text = normalize(this.query());
    return (this.data.data()?.providers ?? []).filter(
      (provider) =>
        (!this.tab() || provider.status === this.tab()) &&
        (!text || normalize(`${fullName(provider)} ${provider.email ?? ''}`).includes(text)),
    );
  });
  protected readonly visible = computed(() => pageOf(this.results(), this.page()));
  /** Comptes PROVIDER qui n'ont pas encore de fiche. */
  protected readonly withoutProfile = computed(() => {
    const data = this.data.data();
    const linked = new Set(data?.providers.map((provider) => provider.userId));
    return (data?.users ?? []).filter((user) => user.role === 'PROVIDER' && !linked.has(user.id));
  });

  protected filter(tab: ProviderStatus | null): void {
    this.tab.set(tab);
    this.page.set(0);
  }

  protected search(value: string): void {
    this.query.set(value);
    this.page.set(0);
  }

  protected async act(action: 'activate' | 'suspend', provider: Provider): Promise<void> {
    const updated = await this.actions[action](provider);
    if (updated) {
      this.data.update((data) => ({
        ...data,
        providers: data.providers.map((item) => (item.id === updated.id ? updated : item)),
      }));
    }
  }

  protected create(user: User): void {
    this.api.createForUser(user.id).subscribe({
      next: (provider) => {
        this.toast.success(`Fiche créée pour ${user.name} ${user.lastname}.`);
        this.data.update((data) => ({ ...data, providers: [...data.providers, provider] }));
      },
      error: (error: unknown) => this.toast.error(error),
    });
  }
}
