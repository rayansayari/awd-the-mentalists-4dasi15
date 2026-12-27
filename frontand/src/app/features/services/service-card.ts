import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CatalogService } from '../../core/models';
import { Icon } from '../../shared/components/icon';
import { DurationPipe, MoneyPipe } from '../../shared/pipes/format.pipes';

@Component({
  selector: 'app-service-card',
  imports: [RouterLink, Icon, MoneyPipe, DurationPipe],
  template: `
    <a class="card" [routerLink]="[base(), service().id]">
      <span class="category">{{ category() }}</span>
      <h3>{{ service().name }}</h3>
      <p>{{ service().description || 'Aucune description.' }}</p>
      <span class="foot">
        <span class="tag-price">{{ service().price | money }}</span>
        <span class="time"><app-icon name="clock" [size]="15" />{{ service().duration | duration }}</span>
      </span>
    </a>
  `,
  styles: `
    :host {
      display: block;
    }
    .card {
      display: flex;
      flex-direction: column;
      gap: 0.4rem;
      block-size: 100%;
      color: inherit;
      text-decoration: none;
      transition: transform 0.18s, box-shadow 0.18s, border-color 0.18s;
    }
    .card:hover {
      transform: translateY(-3px);
      border-color: var(--line-strong);
      box-shadow: var(--shadow);
    }
    .category {
      color: var(--accent);
      font-weight: 600;
      font-size: 0.89rem;
    }
    h3 {
      font-size: 1.18rem;
    }
    p {
      display: -webkit-box;
      -webkit-line-clamp: 2;
      -webkit-box-orient: vertical;
      overflow: hidden;
      color: var(--ink-2);
    }
    .foot {
      display: flex;
      align-items: baseline;
      justify-content: space-between;
      margin-block-start: auto;
      padding-block-start: 0.7rem;
    }
    .time {
      display: inline-flex;
      align-items: center;
      gap: 0.35rem;
      color: var(--ink-2);
      font-size: 0.93rem;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ServiceCard {
  readonly service = input.required<CatalogService>();
  readonly category = input('');
  /** Racine du catalogue : publique ou dans l'espace client. */
  readonly base = input.required<string>();
}
