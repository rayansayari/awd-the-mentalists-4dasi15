import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Porte à deux battants, inspirée des portes cloutées de Sidi Bou Saïd. Elle s'ouvre sur le contenu projeté. */
@Component({
  selector: 'app-door',
  template: `
    <div class="arch">
      <div class="inside"><ng-content /></div>
      @if (animated()) {
        <div class="leaf left" aria-hidden="true"><i></i></div>
        <div class="leaf right" aria-hidden="true"><i></i></div>
      }
    </div>
  `,
  styleUrl: './door.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Door {
  readonly animated = input(true);
}
