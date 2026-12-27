import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { Review } from '../../core/models';
import { ConfirmOptions, ConfirmService } from '../../core/services/confirm.service';
import { ProviderApi } from '../../core/services/provider-api';
import { ReviewApi } from '../../core/services/review-api';
import { ToastService } from '../../core/services/toast.service';
import { loader } from '../../core/utils/loader';
import { PageHeader } from '../../shared/components/page-header';
import { Pager, pageOf } from '../../shared/components/pager';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { fullName } from '../providers/provider-admin';
import { ReviewItem } from './review-item';

/** Modération. Le backend ne liste les avis que par prestataire : on en choisit un. */
@Component({
  selector: 'app-review-admin',
  imports: [PageHeader, Pager, EmptyState, ErrorState, Skeleton, ReviewItem],
  template: `
    <app-page-header title="Avis" text="Masquez ou supprimez un avis qui ne respecte pas les règles." />
    @if (providers.error(); as error) {
      <app-error [error]="error" (retry)="providers.load()" />
    } @else if (providers.data(); as list) {
      <div class="toolbar">
        <label class="field">
          <span>Prestataire</span>
          <select (change)="choose($any($event.target).value)">
            <option value="">Choisir un prestataire</option>
            @for (provider of list; track provider.id) {
              <option [value]="provider.id">{{ fullName(provider) }}</option>
            }
          </select>
        </label>
      </div>
      @if (providerId() === null) {
        <app-empty icon="star" title="Choisissez un prestataire" text="Ses avis publiés s'afficheront ici." />
      } @else if (reviews.error(); as error) {
        <app-error [error]="error" (retry)="reviews.load()" />
      } @else if (reviews.data(); as list) {
        @if (list.length) {
          <section class="card">
            <ul class="list">
              @for (review of visible(); track review.id) {
                <li class="line">
                  <div>
                    <app-review-item [review]="review">
                      <span class="muted small">Client n° {{ review.clientId }}, réservation n° {{ review.bookingId }}</span>
                    </app-review-item>
                  </div>
                  <div class="line-actions">
                    <button type="button" class="btn btn-quiet btn-small" (click)="hide(review)">Masquer</button>
                    <button type="button" class="btn btn-quiet btn-small" (click)="remove(review)">Supprimer</button>
                  </div>
                </li>
              }
            </ul>
            <app-pager [total]="list.length" [(page)]="page" />
          </section>
        } @else {
          <app-empty icon="star" title="Aucun avis publié pour ce prestataire" />
        }
      } @else {
        <app-skeleton />
      }
    } @else {
      <app-skeleton />
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReviewAdmin {
  private readonly api = inject(ReviewApi);
  private readonly providerApi = inject(ProviderApi);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);

  protected readonly fullName = fullName;
  protected readonly providers = loader(() => this.providerApi.list());
  protected readonly providerId = signal<number | null>(null);
  protected readonly reviews = loader(() => this.api.byProvider(this.providerId()!), { auto: false });
  protected readonly page = signal(0);
  protected readonly visible = computed(() => pageOf(this.reviews.data() ?? [], this.page()));

  protected choose(value: string): void {
    this.page.set(0);
    this.providerId.set(value ? Number(value) : null);
    if (value) {
      this.reviews.reset();
    }
  }

  protected hide(review: Review): Promise<void> {
    return this.moderate(review, this.api.hide(review.id), 'Avis masqué.', {
      title: 'Masquer cet avis ?',
      message: "Il ne comptera plus dans la note. Le backend ne permet pas de l'afficher à nouveau.",
      confirmLabel: "Masquer l'avis",
    });
  }

  protected remove(review: Review): Promise<void> {
    return this.moderate(review, this.api.delete(review.id), 'Avis supprimé.', {
      title: 'Supprimer cet avis ?',
      message: 'Il disparaîtra et ne comptera plus dans la note. Le client ne pourra pas en écrire un autre.',
      confirmLabel: "Supprimer l'avis",
    });
  }

  private async moderate(
    review: Review,
    request: Observable<unknown>,
    message: string,
    options: ConfirmOptions,
  ): Promise<void> {
    if ((await this.confirm.ask({ ...options, danger: true })).confirmed) {
      request.subscribe({
        next: () => {
          this.toast.success(message);
          this.reviews.update((list) => list.filter((item) => item.id !== review.id));
        },
        error: (error: unknown) => this.toast.error(error),
      });
    }
  }
}
