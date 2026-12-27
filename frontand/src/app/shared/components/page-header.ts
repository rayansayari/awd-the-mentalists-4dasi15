import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Icon } from './icon';

@Component({
  selector: 'app-page-header',
  imports: [Icon, RouterLink],
  template: `
    <div>
      @if (back()) {
        <a class="back" [routerLink]="back()"><app-icon name="arrow-left" [size]="16" />{{ backLabel() }}</a>
      }
      <h1>{{ title() }}</h1>
      @if (text()) {
        <p>{{ text() }}</p>
      }
    </div>
    <div class="actions"><ng-content /></div>
  `,
  styles: `
    :host {
      display: flex;
      flex-wrap: wrap;
      align-items: end;
      justify-content: space-between;
      gap: 1rem;
      margin-block-end: 1.5rem;
    }
    p {
      margin-block-start: 0.3rem;
      max-inline-size: 65ch;
      color: var(--ink-2);
    }
    .back {
      display: inline-flex;
      align-items: center;
      gap: 0.35rem;
      margin-block-end: 0.5rem;
      font-size: 0.9rem;
      text-decoration: none;
    }
    .actions {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.6rem;
    }
    .actions:empty {
      display: none;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PageHeader {
  readonly title = input.required<string>();
  readonly text = input('');
  readonly back = input<string>('');
  readonly backLabel = input('Retour');
}
