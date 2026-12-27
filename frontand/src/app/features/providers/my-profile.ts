import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Provider } from '../../core/models';
import { MyProvider } from '../../core/services/my-provider';
import { Icon } from '../../shared/components/icon';
import { PageHeader } from '../../shared/components/page-header';
import { StatusBadge } from '../../shared/components/status-badge';
import { ProviderEditor } from './provider-editor';
import { ProviderGate } from './provider-gate';
import { ProviderStatusActions } from './provider-status';

@Component({
  selector: 'app-my-profile',
  imports: [PageHeader, ProviderGate, ProviderEditor, StatusBadge, Icon],
  template: `
    <app-page-header title="Ma fiche" text="Ce que les clients voient avant de vous réserver.">
      @if (mine.profile(); as profile) {
        <app-status kind="provider" [value]="profile.status" />
        @if (profile.status === 'ACTIVE') {
          <button type="button" class="btn btn-quiet" (click)="suspend(profile)">Suspendre</button>
        } @else {
          <button type="button" class="btn" [disabled]="busy()" (click)="activate(profile)">Activer ma fiche</button>
        }
      }
    </app-page-header>
    <app-provider-gate>
      @if (mine.profile(); as profile) {
        @if (profile.status !== 'ACTIVE') {
          <p class="notice" data-tone="warn">
            <app-icon name="alert" />
            <span>Votre fiche n'est pas visible. {{ advice() }}</span>
          </p>
        }
        <app-provider-editor [provider]="profile" (changed)="mine.set($event)" (completeness)="counts.set($event)" />
        <div class="remove">
          <button type="button" class="btn btn-quiet" (click)="remove(profile)">Supprimer ma fiche</button>
        </div>
      }
    </app-provider-gate>
  `,
  styles: `
    .notice {
      margin-block-end: 1.25rem;
    }
    .remove {
      margin-block-start: 1.5rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MyProfile {
  protected readonly mine = inject(MyProvider);
  private readonly actions = inject(ProviderStatusActions);
  protected readonly busy = signal(false);
  protected readonly counts = signal<{ skills: number; zones: number; availabilities: number } | null>(null);
  protected readonly advice = computed(() => {
    const counts = this.counts();
    const missing = [
      counts && !counts.skills ? 'une compétence' : '',
      counts && !counts.zones ? 'une zone' : '',
      counts && !counts.availabilities ? 'vos horaires' : '',
    ].filter(Boolean);
    return missing.length
      ? `Ajoutez ${missing.join(', ')}, puis activez-la.`
      : 'Activez-la pour recevoir des réservations.';
  });

  protected async activate(profile: Provider): Promise<void> {
    this.busy.set(true);
    this.apply(await this.actions.activate(profile));
    this.busy.set(false);
  }

  protected async suspend(profile: Provider): Promise<void> {
    this.apply(await this.actions.suspend(profile));
  }

  protected async remove(profile: Provider): Promise<void> {
    if (await this.actions.delete(profile)) {
      this.mine.set(null);
    }
  }

  private apply(profile: Provider | null): void {
    if (profile) {
      this.mine.set(profile);
    }
  }
}
