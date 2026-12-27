import { Injectable, inject } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Booking } from '../../core/models';
import { BookingApi } from '../../core/services/booking-api';
import { ConfirmService } from '../../core/services/confirm.service';
import { ToastService } from '../../core/services/toast.service';
import { DayPipe } from '../../shared/pipes/format.pipes';
import { serviceName } from './booking-rules';

/** Actions sur une réservation, avec confirmation et message. `null` si rien n'a changé. */
@Injectable({ providedIn: 'root' })
export class BookingActions {
  private readonly api = inject(BookingApi);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);
  private readonly day = new DayPipe();

  accept(booking: Booking): Promise<Booking | null> {
    return this.run(this.api.changeStatus(booking, 'CONFIRMED'), 'Réservation acceptée. Le client est prévenu.');
  }

  async refuse(booking: Booking): Promise<Booking | null> {
    const { confirmed, reason } = await this.confirm.ask({
      title: 'Refuser cette réservation ?',
      message: `${this.describe(booking)}. Le client sera prévenu, et remboursé s'il a déjà payé.`,
      confirmLabel: 'Refuser la réservation',
      reasonLabel: 'Motif (facultatif)',
      danger: true,
    });
    return confirmed ? this.run(this.api.cancel(booking.id, reason), 'Réservation refusée.') : null;
  }

  async cancel(booking: Booking): Promise<Booking | null> {
    const { confirmed, reason } = await this.confirm.ask({
      title: 'Annuler cette réservation ?',
      message: `${this.describe(booking)}. Un paiement déjà fait est remboursé automatiquement. L'annulation est définitive.`,
      confirmLabel: 'Annuler la réservation',
      reasonLabel: 'Motif (facultatif)',
      danger: true,
    });
    return confirmed ? this.run(this.api.cancel(booking.id, reason), 'Réservation annulée.') : null;
  }

  async complete(booking: Booking): Promise<Booking | null> {
    const { confirmed } = await this.confirm.ask({
      title: 'Le service est terminé ?',
      message: `${this.describe(booking)}. Le client pourra ensuite donner son avis. Ce statut est définitif.`,
      confirmLabel: 'Marquer comme terminée',
    });
    return confirmed ? this.run(this.api.complete(booking.id), 'Réservation terminée.') : null;
  }

  private describe(booking: Booking): string {
    return `${serviceName(booking)}, ${this.day.transform(booking.bookingDate, 'long')} à ${booking.startTime.slice(0, 5)}`;
  }

  private async run(request: Observable<Booking>, message: string): Promise<Booking | null> {
    try {
      const booking = await firstValueFrom(request);
      this.toast.success(message);
      return booking;
    } catch (error) {
      this.toast.error(error);
      return null;
    }
  }
}
