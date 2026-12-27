import { ChangeDetectionStrategy, Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { forkJoin } from 'rxjs';
import { MyProvider } from '../../core/services/my-provider';
import { ReviewApi } from '../../core/services/review-api';
import { loader } from '../../core/utils/loader';
import { Chart } from '../../shared/components/chart';
import { PageHeader } from '../../shared/components/page-header';
import { Pager, pageOf } from '../../shared/components/pager';
import { Stars } from '../../shared/components/stars';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { ProviderGate } from '../providers/provider-gate';
import { ReviewItem } from './review-item';

@Component({
  selector: 'app-received-reviews',
  imports: [PageHeader, ProviderGate, Chart, Stars, ReviewItem, Pager, EmptyState, ErrorState, Skeleton],
  template: `
    <app-page-header title="Avis reçus" />
    <app-provider-gate>
      @if (data.error(); as error) {
        <app-error [error]="error" (retry)="data.load()" />
      } @else if (data.data(); as content) {
        @if (content.list.length) {
          <div class="with-aside">
            <section class="card">
              <ul class="list">
                @for (review of visible(); track review.id) {
                  <li><app-review-item [review]="review" /></li>
                }
              </ul>
              <app-pager [total]="content.list.length" [(page)]="page" />
            </section>
            <aside class="stack">
              @if (content.summary; as summary) {
                <section class="card stack">
                  <h2>Note moyenne</h2>
                  <p class="average">{{ average() }} <span class="muted">sur 5</span></p>
                  <app-stars [value]="summary.averageRating ?? 0" [size]="22" />
                  <p class="muted">{{ summary.ratingCount }} avis</p>
                </section>
              }
              <app-chart title="Répartition des notes" kind="bars" unit="Avis" [points]="distribution()" />
            </aside>
          </div>
        } @else {
          <app-empty icon="star" title="Aucun avis pour le moment" text="Un client peut vous noter une fois le service terminé." />
        }
      } @else {
        <app-skeleton />
      }
    </app-provider-gate>
  `,
  styles: `
    .average {
      font: 650 2.6rem/1 var(--font-display);
    }
    .average span {
      font: 400 1rem var(--font-body);
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReceivedReviews {
  private readonly api = inject(ReviewApi);
  private readonly mine = inject(MyProvider);

  protected readonly data = loader(
    () => {
      const id = this.mine.profile()!.id;
      return forkJoin({ list: this.api.byProvider(id), summary: this.api.summary(id) });
    },
    { auto: false },
  );
  protected readonly page = signal(0);
  protected readonly visible = computed(() => pageOf(this.data.data()?.list ?? [], this.page()));
  protected readonly average = computed(() =>
    (this.data.data()?.summary?.averageRating ?? 0).toLocaleString('fr-FR', { maximumFractionDigits: 1 }),
  );
  protected readonly distribution = computed(() =>
    [5, 4, 3, 2, 1].map((rating) => ({
      label: rating > 1 ? `${rating} étoiles` : '1 étoile',
      value: (this.data.data()?.list ?? []).filter((review) => review.rating === rating).length,
    })),
  );

  constructor() {
    effect(() => {
      if (this.mine.profile()) {
        untracked(() => this.data.load());
      }
    });
  }
}
