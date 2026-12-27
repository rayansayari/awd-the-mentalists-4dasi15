import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { ToastService } from '../../core/services/toast.service';
import { Icon } from './icon';

@Component({
  selector: 'app-toast-host',
  imports: [Icon],
  template: `
    <div class="stack" aria-live="polite">
      @for (toast of toasts.toasts(); track toast.id) {
        <div class="toast" [attr.data-tone]="toast.tone" [attr.role]="toast.tone === 'danger' ? 'alert' : 'status'">
          <app-icon
            [name]="toast.tone === 'ok' ? 'circle-check' : toast.tone === 'danger' ? 'alert' : 'bell'"
            [size]="20"
          />
          <p>{{ toast.message }}</p>
          <button type="button" class="icon-btn" aria-label="Fermer le message" (click)="toasts.dismiss(toast.id)">
            <app-icon name="close" [size]="16" />
          </button>
        </div>
      }
    </div>
  `,
  styles: `
    .stack {
      position: fixed;
      inset-block-end: 1rem;
      inset-inline-end: 1rem;
      z-index: 60;
      display: grid;
      gap: 0.6rem;
      inline-size: min(25rem, calc(100vw - 2rem));
      pointer-events: none;
    }
    .toast {
      display: flex;
      align-items: flex-start;
      gap: 0.7rem;
      padding: 0.8rem 0.6rem 0.8rem 1rem;
      border-radius: var(--radius);
      background: var(--surface);
      border: 1px solid var(--line);
      box-shadow: var(--shadow-lg);
      pointer-events: auto;
      animation: slide 0.25s ease-out;
    }
    p {
      flex: 1;
      overflow-wrap: anywhere;
    }
    .icon-btn {
      margin-block: -0.35rem;
    }
    [data-tone='ok'] > app-icon {
      color: var(--ok);
    }
    [data-tone='danger'] > app-icon {
      color: var(--danger);
    }
    [data-tone='info'] > app-icon {
      color: var(--primary);
    }
    @keyframes slide {
      from {
        opacity: 0;
        transform: translateX(24px);
      }
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ToastHost {
  protected readonly toasts = inject(ToastService);
}
