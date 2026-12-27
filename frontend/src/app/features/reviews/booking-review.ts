import { ChangeDetectionStrategy, Component, OnInit, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin, map } from 'rxjs';
import { Booking, Review } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { ReviewApi } from '../../core/services/review-api';
import { loader } from '../../core/utils/loader';
import { ErrorState, Skeleton } from '../../shared/components/states';
import { ReviewForm } from './review-form';
import { ReviewItem } from './review-item';

/** Avis du client sur une réservation terminée. Le backend dit si la réservation peut être évaluée. */
@Component({
  selector: 'app-booking-review',
  imports: [ReviewForm, ReviewItem, ErrorState, Skeleton, RouterLink],
  template: `
    <section class="card">
      <h2>Votre avis</h2>
      @if (state.error(); as error) {
        <app-error [error]="error" (retry)="state.load()" />
      } @else if (state.data(); as data) {
        @if (data.review; as review) {
          <app-review-item [review]="review"><a routerLink="/client/avis">Gérer mes avis</a></app-review-item>
        } @else if (data.eligibility.eligible) {
          <app-review-form [booking]="booking()" (saved)="show($event)" />
        } @else {
          <p class="muted">{{ data.eligibility.reason }}.</p>
        }
      } @else {
        <app-skeleton [count]="1" />
      }
    </section>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class BookingReview implements OnInit {
  readonly booking = input.required<Booking>();
  private readonly api = inject(ReviewApi);
  private readonly auth = inject(AuthService);

  protected readonly state = loader(
    () =>
      forkJoin({
        eligibility: this.api.eligibility(this.booking().id),
        review: this.api
          .byClient(this.auth.userId())
          .pipe(map((reviews) => reviews.find((review) => review.bookingId === this.booking().id) ?? null)),
      }),
    { auto: false },
  );

  ngOnInit(): void {
    this.state.load();
  }

  protected show(review: Review): void {
    this.state.update((data) => ({ ...data, review }));
  }
}
