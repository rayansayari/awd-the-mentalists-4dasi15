import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { ApiError } from '../../core/utils/api-error';
import { Icon, IconName } from './icon';

/** Formes grises pendant un chargement. */
@Component({
  selector: 'app-skeleton',
  template: `
    <span class="sr-only" role="status">Chargement…</span>
    <div aria-hidden="true" [class]="'sk-' + kind()">
      @for (item of items(); track item) {
        <div class="sk"></div>
      }
    </div>
  `,
  styles: `
    .sk {
      border-radius: var(--radius);
      background: linear-gradient(100deg, var(--surface-2) 35%, var(--line) 50%, var(--surface-2) 65%);
      background-size: 300% 100%;
      animation: shimmer 1.5s linear infinite;
    }
    .sk-cards {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(100%, 17rem), 1fr));
      gap: 1rem;
    }
    .sk-cards .sk {
      block-size: 11rem;
    }
    .sk-rows {
      display: grid;
      gap: 0.6rem;
    }
    .sk-rows .sk {
      block-size: 3.4rem;
    }
    .sk-tiles {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 11rem), 1fr));
      gap: 1rem;
    }
    .sk-tiles .sk {
      block-size: 6.2rem;
    }
    .sk-block .sk {
      block-size: 16rem;
    }
    @keyframes shimmer {
      from {
        background-position: 100% 0;
      }
      to {
        background-position: 0 0;
      }
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Skeleton {
  readonly kind = input<'cards' | 'rows' | 'tiles' | 'block'>('rows');
  readonly count = input(4);
  protected readonly items = computed(() =>
    Array.from({ length: this.kind() === 'block' ? 1 : this.count() }, (_, index) => index),
  );
}

/** Écran vide : dit quoi faire ensuite (lien ou bouton projeté). */
@Component({
  selector: 'app-empty',
  imports: [Icon],
  template: `
    <app-icon [name]="icon()" [size]="26" />
    <p class="title">{{ title() }}</p>
    @if (text()) {
      <p class="text">{{ text() }}</p>
    }
    <ng-content />
  `,
  styles: `
    :host {
      display: grid;
      justify-items: center;
      gap: 0.5rem;
      padding: 2.5rem 1.25rem;
      text-align: center;
      border: 1.5px dashed var(--line-strong);
      border-radius: var(--radius-lg);
      color: var(--ink-2);
    }
    app-icon {
      color: var(--ink-3);
    }
    .title {
      font-weight: 650;
      color: var(--ink);
    }
    .text {
      max-inline-size: 46ch;
      margin-block-end: 0.4rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class EmptyState {
  readonly icon = input<IconName>('inbox');
  readonly title = input.required<string>();
  readonly text = input('');
}

@Component({
  selector: 'app-error',
  imports: [Icon],
  template: `
    <app-icon name="alert" [size]="22" />
    <p>{{ error().message }}</p>
    @if (error().status !== 403 && error().status !== 404) {
      <button type="button" class="btn btn-quiet" (click)="retry.emit()">
        <app-icon name="refresh" [size]="16" />Réessayer
      </button>
    }
  `,
  host: { role: 'alert' },
  styles: `
    :host {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.75rem;
      padding: 1rem 1.25rem;
      border-radius: var(--radius);
      background: var(--danger-soft);
      color: var(--danger-ink);
    }
    p {
      flex: 1 1 16rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ErrorState {
  readonly error = input.required<ApiError>();
  readonly retry = output<void>();
}
