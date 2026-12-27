import { ChangeDetectionStrategy, Component, OnInit, inject, input, output, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { Review, ReviewUpdateRequest } from '../../core/models';
import { ReviewApi } from '../../core/services/review-api';
import { ToastService } from '../../core/services/toast.service';
import { ApiError, toApiError } from '../../core/utils/api-error';
import { applyServerErrors, orNull } from '../../core/utils/forms';
import { FieldError } from '../../shared/components/field-error';
import { StarsInput } from '../../shared/components/stars';

/** Ajoute ou modifie un avis. */
@Component({
  selector: 'app-review-form',
  imports: [ReactiveFormsModule, StarsInput, FieldError],
  template: `
    <form class="form" [formGroup]="form" (ngSubmit)="submit()">
      @if (error(); as failure) {
        <p class="form-error" role="alert">{{ failure.message }}</p>
      }
      <div>
        <app-stars-input formControlName="rating" />
        @if (form.controls.rating.touched && form.controls.rating.invalid) {
          <span class="field-error">Choisissez une note de 1 à 5.</span>
        }
      </div>
      <label class="field">
        <span>Commentaire (facultatif)</span>
        <textarea rows="4" formControlName="comment" maxlength="1000"></textarea>
        <app-field-error [control]="form.controls.comment" />
      </label>
      <div class="form-actions">
        @if (review()) {
          <button type="button" class="btn btn-quiet" (click)="cancelled.emit()">Ne rien changer</button>
        }
        <button type="submit" class="btn" [disabled]="busy()">
          {{ busy() ? 'Envoi…' : review() ? 'Enregistrer' : 'Publier mon avis' }}
        </button>
      </div>
    </form>
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReviewForm implements OnInit {
  /** Avis à modifier, ou rien pour en créer un. */
  readonly review = input<Review | null>(null);
  readonly booking = input<{ id: number; providerId: number } | null>(null);
  readonly saved = output<Review>();
  readonly cancelled = output<void>();

  private readonly api = inject(ReviewApi);
  private readonly toast = inject(ToastService);
  protected readonly busy = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly form = inject(NonNullableFormBuilder).group({
    rating: [0, [Validators.min(1), Validators.max(5)]],
    comment: ['', Validators.maxLength(1000)],
  });

  ngOnInit(): void {
    const review = this.review();
    if (review) {
      this.form.setValue({ rating: review.rating, comment: review.comment ?? '' });
    }
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) {
      return;
    }
    const { rating, comment } = this.form.getRawValue();
    this.busy.set(true);
    this.error.set(null);
    this.request({ rating, comment: orNull(comment) }).subscribe({
      next: (review) => {
        this.busy.set(false);
        this.toast.success(this.review() ? 'Avis modifié.' : 'Merci, votre avis est publié.');
        this.saved.emit(review);
      },
      error: (error: unknown) => {
        const failure = toApiError(error);
        this.busy.set(false);
        this.error.set(failure);
        applyServerErrors(this.form, failure);
      },
    });
  }

  private request(content: ReviewUpdateRequest): Observable<Review> {
    const review = this.review();
    if (review) {
      return this.api.update(review.id, content);
    }
    const booking = this.booking()!;
    return this.api.create({ bookingId: booking.id, providerId: booking.providerId, ...content });
  }
}
