import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ProviderPublicProfile } from '../../core/models';
import { ReviewApi } from '../../core/services/review-api';
import { loader } from '../../core/utils/loader';
import { Avatar } from '../../shared/components/avatar';
import { Icon } from '../../shared/components/icon';
import { Stars } from '../../shared/components/stars';

@Component({
  selector: 'app-provider-card',
  imports: [RouterLink, Avatar, Icon, Stars],
  template: `
    <article class="card">
      <div class="person">
        <app-avatar [name]="provider().professionalName" [size]="46" />
        <div>
          <h3>{{ provider().professionalName }}</h3>
          @if (rating.data(); as summary) {
            <span class="rating">
              <app-stars [value]="summary.averageRating ?? 0" [size]="14" />
              {{ average() }} ({{ summary.ratingCount }})
            </span>
          } @else {
            <span class="rating">{{ rating.loading() ? '…' : 'Pas encore noté' }}</span>
          }
        </div>
      </div>
      <p>{{ provider().description || "Ce prestataire n'a pas encore rédigé sa présentation." }}</p>
      <ul class="chips">
        @for (skill of provider().skills.slice(0, 4); track skill) {
          <li class="chip">{{ skill }}</li>
        }
      </ul>
      <p class="where">
        <app-icon name="pin" [size]="15" />{{ provider().serviceZones.join(', ') || 'Zone non précisée' }}
      </p>
      @if (linked()) {
        <div class="foot">
          <a [routerLink]="['/client/prestataires', provider().id]">Voir la fiche</a>
          @if (bookQuery(); as query) {
            <a
              class="btn btn-small"
              [routerLink]="['/client/reserver', query.service]"
              [queryParams]="{ prestataire: provider().id }"
              >Réserver</a
            >
          }
        </div>
      }
    </article>
  `,
  styles: `
    .card {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
      block-size: 100%;
      transition: box-shadow 0.18s, border-color 0.18s;
    }
    .card:hover {
      border-color: var(--line-strong);
      box-shadow: var(--shadow);
    }
    .rating {
      display: inline-flex;
      align-items: center;
      gap: 0.35rem;
      color: var(--ink-2);
      font-size: 0.9rem;
    }
    p {
      display: -webkit-box;
      -webkit-line-clamp: 3;
      -webkit-box-orient: vertical;
      overflow: hidden;
      color: var(--ink-2);
    }
    .where {
      display: flex;
      align-items: center;
      gap: 0.35rem;
      font-size: 0.93rem;
    }
    .foot {
      display: flex;
      align-items: center;
      justify-content: space-between;
      min-block-size: 2.2rem;
      margin-block-start: auto;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProviderCard implements OnInit {
  readonly provider = input.required<ProviderPublicProfile>();
  readonly linked = input(true);
  readonly bookQuery = input<{ service: number } | null>(null);

  private readonly reviews = inject(ReviewApi);
  protected readonly rating = loader(() => this.reviews.summary(this.provider().id), { auto: false });
  protected readonly average = computed(() =>
    (this.rating.data()?.averageRating ?? 0).toLocaleString('fr-FR', { maximumFractionDigits: 1 }),
  );

  ngOnInit(): void {
    this.rating.load();
  }
}
