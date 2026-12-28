import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { StatusKind, statusLabel } from '../labels';
import { Icon } from './icon';

@Component({
  selector: 'app-status',
  imports: [Icon],
  template: `<span class="badge" [attr.data-tone]="label().tone">
    <app-icon [name]="label().icon" [size]="14" />{{ label().text }}
  </span>`,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class StatusBadge {
  readonly kind = input.required<StatusKind>();
  readonly value = input.required<string>();
  protected readonly label = computed(() => statusLabel(this.kind(), this.value()));
}
