import { ChangeDetectionStrategy, Component, computed, input, model } from '@angular/core';
import { Availability } from '../../core/models';
import { addDays, parseIsoDate, toIsoDate } from '../../core/utils/date';
import { TimeSlot, buildSlots } from '../../core/utils/slots';
import { DayPipe } from '../../shared/pipes/format.pipes';

const WEEKDAY = new Intl.DateTimeFormat('fr-FR', { weekday: 'short' });
const MONTH = new Intl.DateTimeFormat('fr-FR', { month: 'short' });

/** Choix d'un jour puis d'une heure, selon les disponibilités du prestataire. */
@Component({
  selector: 'app-slot-picker',
  imports: [DayPipe],
  templateUrl: './slot-picker.html',
  styleUrl: './slot-picker.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SlotPicker {
  readonly availabilities = input.required<Availability[]>();
  readonly duration = input.required<number>();
  readonly date = model('');
  readonly slot = model<TimeSlot | null>(null);

  protected readonly today = toIsoDate(new Date());
  protected readonly days = computed(() =>
    Array.from({ length: 14 }, (_, index) => {
      const day = addDays(new Date(), index);
      const value = toIsoDate(day);
      return {
        value,
        weekday: WEEKDAY.format(day),
        number: day.getDate(),
        month: MONTH.format(day),
        open: buildSlots(value, this.duration(), this.availabilities()).length > 0,
      };
    }),
  );
  protected readonly slots = computed(() =>
    this.date() ? buildSlots(this.date(), this.duration(), this.availabilities()) : [],
  );

  protected pickDate(value: string): void {
    // Un champ date en cours de saisie donne une valeur vide.
    if (value && !Number.isNaN(parseIsoDate(value).getTime())) {
      this.date.set(value);
      this.slot.set(null);
    }
  }
}
