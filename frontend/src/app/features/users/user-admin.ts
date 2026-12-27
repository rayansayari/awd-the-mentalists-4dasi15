import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable, concat, last } from 'rxjs';
import { Role, User } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { ConfirmService } from '../../core/services/confirm.service';
import { ToastService } from '../../core/services/toast.service';
import { UserApi } from '../../core/services/user-api';
import { ApiError, toApiError } from '../../core/utils/api-error';
import { applyServerErrors, notBlank } from '../../core/utils/forms';
import { loader } from '../../core/utils/loader';
import { Avatar } from '../../shared/components/avatar';
import { FieldError } from '../../shared/components/field-error';
import { Icon } from '../../shared/components/icon';
import { Modal } from '../../shared/components/modal';
import { PageHeader } from '../../shared/components/page-header';
import { Pager, pageOf } from '../../shared/components/pager';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { DayPipe } from '../../shared/pipes/format.pipes';
import { normalize } from '../services/service-list';

const TABS: { value: Role | null; label: string }[] = [
  { value: null, label: 'Tous' },
  { value: 'CLIENT', label: 'Clients' },
  { value: 'PROVIDER', label: 'Prestataires' },
  { value: 'ADMIN', label: 'Administrateurs' },
];

@Component({
  selector: 'app-user-admin',
  imports: [ReactiveFormsModule, PageHeader, Avatar, Icon, Modal, FieldError, Pager, EmptyState, ErrorState, Skeleton, StatusBadge, DayPipe],
  templateUrl: './user-admin.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class UserAdmin {
  private readonly api = inject(UserApi);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);
  protected readonly myId = inject(AuthService).userId();

  protected readonly users = loader(() => this.api.list());
  protected readonly tabs = TABS;
  protected readonly tab = signal<Role | null>(null);
  protected readonly query = signal('');
  protected readonly page = signal(0);
  protected readonly counts = computed(() => {
    const users = this.users.data() ?? [];
    return new Map(TABS.map(({ value }) => [value, users.filter((user) => !value || user.role === value).length]));
  });
  protected readonly results = computed(() => {
    const text = normalize(this.query());
    return (this.users.data() ?? []).filter(
      (user) =>
        (!this.tab() || user.role === this.tab()) &&
        (!text || normalize(`${user.name} ${user.lastname} ${user.email}`).includes(text)),
    );
  });
  protected readonly visible = computed(() => pageOf(this.results(), this.page()));

  protected readonly editing = signal<User | null>(null);
  protected readonly busy = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly form = inject(NonNullableFormBuilder).group({
    name: ['', [Validators.required, notBlank, Validators.maxLength(100)]],
    lastname: ['', [Validators.required, notBlank, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
    role: 'CLIENT' as Role,
  });

  protected filter(tab: Role | null): void {
    this.tab.set(tab);
    this.page.set(0);
  }

  protected search(value: string): void {
    this.query.set(value);
    this.page.set(0);
  }

  protected edit(user: User): void {
    const { name, lastname, email, role } = user;
    this.form.reset({ name, lastname, email, role });
    // Un administrateur qui se retire son propre rôle perdrait l'accès à cette page.
    this.form.controls.role[user.id === this.myId ? 'disable' : 'enable']();
    this.error.set(null);
    this.editing.set(user);
  }

  protected save(): void {
    const user = this.editing();
    this.form.markAllAsTouched();
    if (!user || this.form.invalid || this.busy()) {
      return;
    }
    const { role, ...identity } = this.form.getRawValue();
    const requests: Observable<User>[] = [this.api.update(user.id, identity)];
    if (role !== user.role) {
      requests.push(this.api.changeRole(user.id, role));
    }
    this.busy.set(true);
    this.error.set(null);
    concat(...requests)
      .pipe(last())
      .subscribe({
        next: (updated) => {
          this.busy.set(false);
          this.editing.set(null);
          this.toast.success(
            role === user.role
              ? 'Utilisateur mis à jour.'
              : 'Rôle changé. Il prend effet à la prochaine connexion, ou dans 15 minutes au plus.',
          );
          this.users.update((users) => users.map((item) => (item.id === updated.id ? updated : item)));
        },
        error: (error: unknown) => {
          const failure = toApiError(error);
          this.busy.set(false);
          this.error.set(failure);
          applyServerErrors(this.form, failure);
        },
      });
  }

  protected async remove(user: User): Promise<void> {
    const { confirmed } = await this.confirm.ask({
      title: `Supprimer le compte de ${user.name} ${user.lastname} ?`,
      message: `Le compte ${user.email} sera supprimé définitivement. Ses réservations et ses paiements restent dans l'historique.`,
      confirmLabel: 'Supprimer le compte',
      danger: true,
    });
    if (confirmed) {
      this.api.delete(user.id).subscribe({
        next: () => {
          this.toast.success('Compte supprimé.');
          this.users.update((users) => users.filter((item) => item.id !== user.id));
        },
        error: (error: unknown) => this.toast.error(error),
      });
    }
  }
}
