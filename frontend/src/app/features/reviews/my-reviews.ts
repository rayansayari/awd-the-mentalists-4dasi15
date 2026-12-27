import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { Booking, Review } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { BookingApi } from '../../core/services/booking-api';
import { ConfirmService } from '../../core/services/confirm.service';
import { ReviewApi } from '../../core/services/review-api';
import { ToastService } from '../../core/services/toast.service';
import { loader } from '../../core/utils/loader';
import { Icon } from '../../shared/components/icon';
import { Modal } from '../../shared/components/modal';
import { PageHeader } from '../../shared/components/page-header';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { DayPipe } from '../../shared/pipes/format.pipes';
import { providerName, serviceName } from '../bookings/booking-rules';
import { ReviewForm } from './review-form';
import { ReviewItem } from './review-item';

@Component({
  selector: 'app-my-reviews',
  imports: [RouterLink, PageHeader, Icon, Modal, EmptyState, ErrorState, Skeleton, ReviewForm, ReviewItem, DayPipe],
  templateUrl: './my-reviews.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MyReviews {
  private readonly api = inject(ReviewApi);
  private readonly bookings = inject(BookingApi);
  private readonly auth = inject(AuthService);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);

  protected readonly data = loader(() => {
    const id = this.auth.userId();
    return forkJoin({ reviews: this.api.byClient(id), bookings: this.bookings.byClient(id) });
  });
  protected readonly editing = signal<Review | null>(null);
  protected readonly writing = signal<Booking | null>(null);
  protected readonly serviceName = serviceName;
  protected readonly providerName = providerName;

  /** Avis supprimés pendant cette visite : le backend n'en accepte pas un second. */
  private readonly deleted = signal<ReadonlySet<number>>(new Set());
  protected readonly toReview = computed(() => {
    const data = this.data.data();
    const reviewed = new Set(data?.reviews.map((review) => review.bookingId));
    return (data?.bookings ?? []).filter(
      (booking) => booking.status === 'COMPLETED' && !reviewed.has(booking.id) && !this.deleted().has(booking.id),
    );
  });

  protected bookingOf(review: Review): Booking | undefined {
    return this.data.data()?.bookings.find((booking) => booking.id === review.bookingId);
  }

  protected added(review: Review): void {
    this.writing.set(null);
    this.data.update((data) => ({ ...data, reviews: [review, ...data.reviews] }));
  }

  protected edited(review: Review): void {
    this.editing.set(null);
    this.data.update((data) => ({
      ...data,
      reviews: data.reviews.map((item) => (item.id === review.id ? review : item)),
    }));
  }

  protected async remove(review: Review): Promise<void> {
    const { confirmed } = await this.confirm.ask({
      title: 'Supprimer cet avis ?',
      message: 'Il disparaîtra de la fiche du prestataire. Vous ne pourrez pas en écrire un autre pour cette réservation.',
      confirmLabel: "Supprimer l'avis",
      danger: true,
    });
    if (!confirmed) {
      return;
    }
    this.api.delete(review.id).subscribe({
      next: () => {
        this.toast.success('Avis supprimé.');
        this.deleted.update((ids) => new Set([...ids, review.bookingId]));
        this.data.update((data) => ({ ...data, reviews: data.reviews.filter((item) => item.id !== review.id) }));
      },
      error: (error: unknown) => this.toast.error(error),
    });
  }
}
