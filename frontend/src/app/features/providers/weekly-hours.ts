import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { Availability } from '../../core/models';
import { DAYS } from '../../shared/labels';
import { HourPipe } from '../../shared/pipes/format.pipes';

@Component({
  selector: 'app-weekly-hours',
  imports: [HourPipe],
  template: `
    <dl class="facts">
      @for (day of week(); track day.label) {
        <div>
          <dt>{{ day.label }}</dt>
          <dd class="num">
            @for (slot of day.slots; track slot.id) {
              <span>{{ slot.startTime | hour }} à {{ slot.endTime | hour }}</span>
            } @empty {
              <span class="closed">Fermé</span>
            }
          </dd>
        </div>
      }
    </dl>
  `,
  styles: `
    dd {
      display: grid;
    }
    .closed {
      color: var(--ink-3);
      font-weight: 400;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class WeeklyHours {
  readonly availabilities = input.required<Availability[]>();
  protected readonly week = computed(() =>
    DAYS.map(({ value, label }) => ({
      label,
      slots: this.availabilities()
        .filter((slot) => slot.dayOfWeek === value && slot.isAvailable)
        .sort((a, b) => a.startTime.localeCompare(b.startTime)),
    })),
  );
}
