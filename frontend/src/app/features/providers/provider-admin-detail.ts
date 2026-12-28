import { ChangeDetectionStrategy, Component, effect, inject, input, untracked } from '@angular/core';
import { Router } from '@angular/router';
import { Provider } from '../../core/models';
import { ProviderApi } from '../../core/services/provider-api';
import { loader } from '../../core/utils/loader';
import { PageHeader } from '../../shared/components/page-header';
import { ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { fullName } from './provider-admin';
import { ProviderEditor } from './provider-editor';
import { ProviderStatusActions } from './provider-status';

@Component({
  selector: 'app-provider-admin-detail',
  imports: [PageHeader, ProviderEditor, StatusBadge, ErrorState, Skeleton],
  template: `
    @if (provider.error(); as error) {
      <app-page-header title="Prestataire" back="/admin/prestataires" backLabel="Prestataires" />
      <app-error [error]="error" (retry)="provider.load()" />
    } @else if (provider.data(); as data) {
      <app-page-header [title]="fullName(data)" [text]="data.email ?? ''" back="/admin/prestataires" backLabel="Prestataires">
        <app-status kind="provider" [value]="data.status" />
        @if (data.status === 'ACTIVE') {
          <button type="button" class="btn btn-quiet" (click)="act('suspend', data)">Suspendre</button>
        } @else {
          <button type="button" class="btn" (click)="act('activate', data)">Activer</button>
        }
        <button type="button" class="btn btn-quiet" (click)="remove(data)">Supprimer</button>
      </app-page-header>
      <app-provider-editor [provider]="data" (changed)="provider.set($event)" />
    } @else {
      <app-skeleton kind="block" />
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProviderAdminDetail {
  readonly id = input.required<string>();
  private readonly api = inject(ProviderApi);
  private readonly actions = inject(ProviderStatusActions);
  private readonly router = inject(Router);
  protected readonly fullName = fullName;
  protected readonly provider = loader(() => this.api.get(Number(this.id())), { auto: false });

  constructor() {
    effect(() => {
      this.id();
      untracked(() => this.provider.reset());
    });
  }

  protected async act(action: 'activate' | 'suspend', provider: Provider): Promise<void> {
    const updated = await this.actions[action](provider);
    if (updated) {
      this.provider.set(updated);
    }
  }

  protected async remove(provider: Provider): Promise<void> {
    if (await this.actions.delete(provider)) {
      void this.router.navigateByUrl('/admin/prestataires');
    }
  }
}
