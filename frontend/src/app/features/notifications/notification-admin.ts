import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { catchError, forkJoin, of } from 'rxjs';
import { AppNotification, NotificationType, User } from '../../core/models';
import { ConfirmService } from '../../core/services/confirm.service';
import { NotificationApi } from '../../core/services/notification-api';
import { ToastService } from '../../core/services/toast.service';
import { UserApi } from '../../core/services/user-api';
import { ApiError, toApiError } from '../../core/utils/api-error';
import { applyServerErrors, notBlank } from '../../core/utils/forms';
import { loader } from '../../core/utils/loader';
import { FieldError } from '../../shared/components/field-error';
import { Icon } from '../../shared/components/icon';
import { Modal } from '../../shared/components/modal';
import { PageHeader } from '../../shared/components/page-header';
import { Pager, pageOf } from '../../shared/components/pager';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { DayPipe } from '../../shared/pipes/format.pipes';
import { normalize } from '../services/service-list';

/** ADMIN : tout ce que le notification-service a envoyé, et l'envoi d'un message à un utilisateur. */
@Component({
  selector: 'app-notification-admin',
  imports: [ReactiveFormsModule, PageHeader, Icon, Modal, FieldError, Pager, EmptyState, ErrorState, Skeleton, StatusBadge, DayPipe],
  templateUrl: './notification-admin.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NotificationAdmin {
  private readonly api = inject(NotificationApi);
  private readonly users = inject(UserApi);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);

  protected readonly data = loader(() =>
    forkJoin({ list: this.api.list(), users: this.users.list().pipe(catchError(() => of<User[]>([]))) }),
  );
  protected readonly query = signal('');
  protected readonly page = signal(0);
  private readonly names = computed(
    () => new Map(this.data.data()?.users.map((user) => [user.id, `${user.name} ${user.lastname}`])),
  );
  protected readonly results = computed(() => {
    const text = normalize(this.query());
    return (this.data.data()?.list ?? []).filter(
      (item) => !text || normalize(`${item.title} ${item.message} ${this.nameOf(item.userId)}`).includes(text),
    );
  });
  protected readonly visible = computed(() => pageOf(this.results(), this.page()));

  protected readonly composing = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly form = inject(NonNullableFormBuilder).group({
    userId: ['', Validators.required],
    title: ['', [Validators.required, notBlank, Validators.maxLength(255)]],
    message: ['', [Validators.required, notBlank]],
    type: 'SYSTEM' as NotificationType,
  });

  protected nameOf(userId: number): string {
    return this.names().get(userId) ?? `Utilisateur n° ${userId}`;
  }

  protected search(value: string): void {
    this.query.set(value);
    this.page.set(0);
  }

  protected compose(): void {
    this.form.reset();
    this.error.set(null);
    this.composing.set(true);
  }

  protected send(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) {
      return;
    }
    const { userId, ...content } = this.form.getRawValue();
    this.busy.set(true);
    this.error.set(null);
    this.api.send({ userId: Number(userId), ...content }).subscribe({
      next: (sent) => {
        this.busy.set(false);
        this.composing.set(false);
        this.toast.success(`Message envoyé à ${this.nameOf(sent.userId)}.`);
        this.data.update((data) => ({ ...data, list: [sent, ...data.list] }));
      },
      error: (error: unknown) => {
        const failure = toApiError(error);
        this.busy.set(false);
        this.error.set(failure);
        applyServerErrors(this.form, failure);
      },
    });
  }

  protected async remove(item: AppNotification): Promise<void> {
    const { confirmed } = await this.confirm.ask({
      title: 'Supprimer cette notification ?',
      message: `${this.nameOf(item.userId)} ne la verra plus.`,
      confirmLabel: 'Supprimer la notification',
      danger: true,
    });
    if (confirmed) {
      this.api.delete(item.id).subscribe({
        next: () => {
          this.toast.success('Notification supprimée.');
          this.data.update((data) => ({ ...data, list: data.list.filter((other) => other.id !== item.id) }));
        },
        error: (error: unknown) => this.toast.error(error),
      });
    }
  }
}
