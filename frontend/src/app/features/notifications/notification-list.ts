import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { AppNotification } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { NotificationCenter } from '../../core/services/notification-center';
import { ToastService } from '../../core/services/toast.service';
import { loader } from '../../core/utils/loader';
import { Icon } from '../../shared/components/icon';
import { PageHeader } from '../../shared/components/page-header';
import { Pager, pageOf } from '../../shared/components/pager';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { NOTIFICATION_ICON } from '../../shared/labels';
import { AgoPipe } from '../../shared/pipes/format.pipes';

@Component({
  selector: 'app-notification-list',
  imports: [PageHeader, Icon, Pager, EmptyState, ErrorState, Skeleton, AgoPipe],
  templateUrl: './notification-list.html',
  styleUrl: './notification-list.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NotificationList {
  protected readonly center = inject(NotificationCenter);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);

  protected readonly state = loader(() => this.center.load());
  protected readonly unreadOnly = signal(false);
  protected readonly page = signal(0);
  protected readonly results = computed(() =>
    (this.center.list() ?? []).filter((item) => !this.unreadOnly() || item.status !== 'READ'),
  );
  protected readonly visible = computed(() => pageOf(this.results(), this.page()));

  protected filter(unreadOnly: boolean): void {
    this.unreadOnly.set(unreadOnly);
    this.page.set(0);
  }

  protected iconOf(item: AppNotification) {
    return item.category ? NOTIFICATION_ICON[item.category] : 'bell';
  }

  /** Page de la réservation concernée (`referenceId`), quand la catégorie parle d'une réservation. */
  protected linkOf(item: AppNotification): string | null {
    return item.referenceId !== null && item.category?.startsWith('BOOKING_')
      ? `${this.auth.homeUrl()}/reservations/${item.referenceId}`
      : null;
  }

  protected open(item: AppNotification, link: string): void {
    this.read(item);
    void this.router.navigateByUrl(link);
  }

  protected read(item: AppNotification): void {
    if (item.status !== 'READ') {
      this.center.markRead(item).subscribe({ error: (error: unknown) => this.toast.error(error) });
    }
  }

  protected readAll(): void {
    this.center.markAllRead().subscribe({ error: (error: unknown) => this.toast.error(error) });
  }

  protected remove(item: AppNotification): void {
    this.center.remove(item).subscribe({
      next: () => this.toast.success('Notification supprimée.'),
      error: (error: unknown) => this.toast.error(error),
    });
  }
}
