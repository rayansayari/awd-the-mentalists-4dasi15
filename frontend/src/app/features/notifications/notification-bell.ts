import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AppNotification } from '../../core/models';
import { NotificationCenter } from '../../core/services/notification-center';
import { ToastService } from '../../core/services/toast.service';
import { Icon } from '../../shared/components/icon';
import { NOTIFICATION_ICON } from '../../shared/labels';
import { AgoPipe } from '../../shared/pipes/format.pipes';

@Component({
  selector: 'app-notification-bell',
  imports: [RouterLink, Icon, AgoPipe],
  template: `
    <button
      type="button"
      class="icon-btn"
      [attr.aria-expanded]="open()"
      [attr.aria-label]="center.unread() ? 'Notifications, ' + center.unread() + ' non lues' : 'Notifications'"
      (click)="toggle()"
    >
      <app-icon name="bell" [size]="20" />
      @if (center.unread(); as count) {
        <span class="count">{{ count > 99 ? '99+' : count }}</span>
      }
    </button>
    @if (open()) {
      <div class="veil" (click)="open.set(false)"></div>
      <section aria-label="Dernières notifications">
        <header>
          <h2>Notifications</h2>
          @if (center.unread()) {
            <button type="button" (click)="readAll()">Tout marquer comme lu</button>
          }
        </header>
        @if (failed()) {
          <p class="none">Les notifications sont indisponibles pour le moment.</p>
        } @else if (center.list() === null) {
          <p class="none">Chargement…</p>
        } @else {
          <ul>
            @for (item of latest(); track item.id) {
              <li [class.unread]="item.status !== 'READ'">
                <app-icon [name]="iconOf(item)" />
                <div>
                  <strong>{{ item.title }}</strong>
                  <p>{{ item.message }}</p>
                  <small>{{ item.createdAt | ago }}</small>
                </div>
              </li>
            } @empty {
              <li class="none">Vous n'avez aucune notification.</li>
            }
          </ul>
        }
        <a [routerLink]="link()" (click)="open.set(false)">Voir toutes les notifications</a>
      </section>
    }
  `,
  styleUrl: './notification-bell.scss',
  host: { '(document:keydown.escape)': 'open.set(false)' },
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NotificationBell {
  readonly link = input.required<string>();
  protected readonly center = inject(NotificationCenter);
  private readonly toast = inject(ToastService);
  protected readonly open = signal(false);
  protected readonly failed = signal(false);
  protected readonly latest = computed(() => (this.center.list() ?? []).slice(0, 5));

  protected toggle(): void {
    this.open.update((open) => !open);
    if (this.open()) {
      this.failed.set(false);
      this.center.load().subscribe({ error: () => this.failed.set(true) });
    }
  }

  protected readAll(): void {
    this.center.markAllRead().subscribe({ error: (error) => this.toast.error(error) });
  }

  protected iconOf(item: AppNotification) {
    return item.category ? NOTIFICATION_ICON[item.category] : 'bell';
  }
}
