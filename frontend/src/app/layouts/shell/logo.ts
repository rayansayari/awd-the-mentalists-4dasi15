import { ChangeDetectionStrategy, Component } from '@angular/core';

@Component({
  selector: 'app-logo',
  template: `
    <svg viewBox="0 0 32 32" width="28" height="28" aria-hidden="true">
      <path d="M4 30V15a12 12 0 0 1 24 0v15z" fill="currentColor" />
      <g class="cut">
        <path d="M16 4.5V30" stroke-width="1.6" />
        @for (y of [14, 20, 26]; track y) {
          <circle cx="10" [attr.cy]="y" r="1.3" />
          <circle cx="22" [attr.cy]="y" r="1.3" />
        }
      </g>
    </svg>
    <span>ServiceHub</span>
  `,
  styles: `
    :host {
      display: inline-flex;
      align-items: center;
      gap: 0.55rem;
      font: 700 1.2rem/1 var(--font-display);
    }
    .cut {
      fill: var(--logo-cut, var(--surface));
      stroke: var(--logo-cut, var(--surface));
    }
    circle {
      stroke: none;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Logo {}
