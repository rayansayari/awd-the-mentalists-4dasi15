import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { Review } from '../../core/models';
import { Stars } from '../../shared/components/stars';
import { DayPipe } from '../../shared/pipes/format.pipes';

/** Le backend ne donne pas le nom du client : l'avis est affiché sans auteur. */
@Component({
  selector: 'app-review-item',
  imports: [Stars, DayPipe],
  template: `
    <div class="head">
      <app-stars [value]="review().rating" />
      <time [attr.datetime]="review().createdAt">{{ review().createdAt | day }}</time>
    </div>
    <p>{{ review().comment || 'Sans commentaire.' }}</p>
    <ng-content />
  `,
  styles: `
    :host {
      display: grid;
      gap: 0.35rem;
      padding-block: 0.9rem;
    }
    .head {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.25rem 0.75rem;
    }
    time {
      color: var(--ink-3);
      font-size: 0.9rem;
    }
    p {
      overflow-wrap: anywhere;
      white-space: pre-line;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReviewItem {
  readonly review = input.required<Review>();
}
