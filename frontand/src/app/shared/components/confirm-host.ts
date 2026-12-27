import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { ConfirmService } from '../../core/services/confirm.service';
import { Modal } from './modal';

/** Affiche les demandes de confirmation de `ConfirmService`. */
@Component({
  selector: 'app-confirm-host',
  imports: [Modal],
  template: `
    @if (confirm.options(); as options) {
      <app-modal [title]="options.title" (closed)="cancel()">
        <form (submit)="$event.preventDefault(); confirm.answer({ confirmed: true, reason: reason.value.trim() })">
          <p>{{ options.message }}</p>
          <label class="field" [hidden]="!options.reasonLabel">
            <span>{{ options.reasonLabel }}</span>
            <textarea #reason rows="3" maxlength="255"></textarea>
          </label>
          <div class="form-actions">
            <button type="button" class="btn btn-quiet" (click)="cancel()">Ne rien changer</button>
            <button type="submit" class="btn" [class.btn-danger]="options.danger">
              {{ options.confirmLabel }}
            </button>
          </div>
        </form>
      </app-modal>
    }
  `,
  styles: `
    form {
      display: grid;
      gap: 1.1rem;
    }
    p {
      color: var(--ink-2);
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ConfirmHost {
  protected readonly confirm = inject(ConfirmService);

  protected cancel(): void {
    this.confirm.answer({ confirmed: false, reason: '' });
  }
}
