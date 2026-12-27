import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { MyProvider } from '../../core/services/my-provider';
import { ToastService } from '../../core/services/toast.service';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';

/**
 * Affiche le contenu seulement quand la fiche professionnelle est chargée. Un compte PROVIDER
 * qui n'en a pas encore est invité à la créer.
 */
@Component({
  selector: 'app-provider-gate',
  imports: [Skeleton, ErrorState, EmptyState],
  template: `
    @if (mine.error(); as error) {
      <app-error [error]="error" (retry)="mine.load()" />
    } @else if (mine.loading()) {
      <app-skeleton kind="block" />
    } @else if (mine.missing()) {
      <app-empty
        icon="briefcase"
        title="Créez votre fiche professionnelle"
        text="Elle présente vos compétences, vos zones et vos horaires. Les clients la voient dès que vous l'activez."
      >
        <button type="button" class="btn" [disabled]="busy()" (click)="create()">
          {{ busy() ? 'Création…' : 'Créer ma fiche' }}
        </button>
      </app-empty>
    } @else {
      <ng-content />
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProviderGate {
  protected readonly mine = inject(MyProvider);
  private readonly toast = inject(ToastService);
  protected readonly busy = signal(false);

  protected create(): void {
    this.busy.set(true);
    this.mine.create().subscribe({
      next: () => {
        this.busy.set(false);
        this.toast.success('Fiche créée. Complétez-la, puis activez-la.');
      },
      error: (error: unknown) => {
        this.busy.set(false);
        this.toast.error(error);
      },
    });
  }
}
