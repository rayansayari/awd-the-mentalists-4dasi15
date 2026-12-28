import { ChangeDetectionStrategy, Component, computed, input, model } from '@angular/core';
import { Icon } from './icon';

export const PAGE_SIZE = 10;

/** Pagination locale : le backend renvoie des listes complètes. */
@Component({
  selector: 'app-pager',
  imports: [Icon],
  template: `
    @if (pages() > 1) {
      <nav aria-label="Pages">
        <button type="button" class="icon-btn" aria-label="Page précédente" [disabled]="page() === 0" (click)="page.set(page() - 1)">
          <app-icon name="chevron-left" />
        </button>
        <span>Page {{ page() + 1 }} sur {{ pages() }}</span>
        <button type="button" class="icon-btn" aria-label="Page suivante" [disabled]="page() + 1 >= pages()" (click)="page.set(page() + 1)">
          <app-icon name="chevron-right" />
        </button>
      </nav>
    }
  `,
  styles: `
    nav {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 0.75rem;
      padding-block-start: 1rem;
      color: var(--ink-2);
      font-size: 0.92rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Pager {
  readonly total = input.required<number>();
  readonly size = input(PAGE_SIZE);
  readonly page = model(0);
  protected readonly pages = computed(() => Math.ceil(this.total() / this.size()));
}

export const pageOf = <T>(items: readonly T[], page: number, size = PAGE_SIZE): T[] =>
  items.slice(page * size, (page + 1) * size);
