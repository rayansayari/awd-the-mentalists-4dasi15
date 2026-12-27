import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Icon, IconName } from './icon';

@Component({
  selector: 'app-stat',
  imports: [Icon, RouterLink],
  template: `
    <a class="card tile" [routerLink]="link()">
      <span class="label"><app-icon [name]="icon()" [size]="17" />{{ label() }}</span>
      <span class="value">{{ value() }}</span>
      @if (hint()) {
        <span class="hint">{{ hint() }}</span>
      }
    </a>
  `,
  styles: `
    .tile {
      display: grid;
      align-content: start;
      gap: 0.25rem;
      block-size: 100%;
      padding: 1rem 1.15rem;
      color: inherit;
      text-decoration: none;
      transition: transform 0.18s, box-shadow 0.18s;
    }
    .tile:hover {
      transform: translateY(-2px);
      box-shadow: var(--shadow);
    }
    .label {
      display: flex;
      align-items: center;
      gap: 0.45rem;
      color: var(--ink-2);
      font-size: 0.92rem;
    }
    .value {
      font: 650 1.75rem/1.2 var(--font-display);
      letter-spacing: -0.01em;
    }
    .hint {
      font-size: 0.87rem;
      color: var(--ink-3);
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class StatTile {
  readonly icon = input.required<IconName>();
  readonly label = input.required<string>();
  readonly value = input.required<string | number>();
  readonly hint = input('');
  readonly link = input.required<string>();
}
