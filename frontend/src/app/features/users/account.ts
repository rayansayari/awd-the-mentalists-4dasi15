import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { switchMap, tap } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { ConfirmService } from '../../core/services/confirm.service';
import { ToastService } from '../../core/services/toast.service';
import { UserApi } from '../../core/services/user-api';
import { ApiError, toApiError } from '../../core/utils/api-error';
import { applyServerErrors, matchValidator, notBlank } from '../../core/utils/forms';
import { loader } from '../../core/utils/loader';
import { Avatar } from '../../shared/components/avatar';
import { FieldError } from '../../shared/components/field-error';
import { PageHeader } from '../../shared/components/page-header';
import { ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { DayPipe } from '../../shared/pipes/format.pipes';

/** Compte de l'utilisateur connecté, quel que soit son rôle. */
@Component({
  selector: 'app-account',
  imports: [ReactiveFormsModule, PageHeader, Avatar, FieldError, ErrorState, Skeleton, StatusBadge, DayPipe],
  templateUrl: './account.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Account {
  private readonly api = inject(UserApi);
  private readonly auth = inject(AuthService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly profile = this.fb.group({
    name: ['', [Validators.required, notBlank, Validators.maxLength(100)]],
    lastname: ['', [Validators.required, notBlank, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
    imageUrl: ['', [Validators.maxLength(500), Validators.pattern(/^https?:\/\/\S+$/)]],
  });
  protected readonly password = this.fb.group(
    {
      currentPassword: ['', Validators.required],
      newPassword: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(100)]],
      confirmation: ['', Validators.required],
    },
    { validators: matchValidator('newPassword', 'confirmation') },
  );

  protected readonly user = loader(() =>
    this.api.me().pipe(
      tap((user) => {
        this.auth.updateUser(user);
        this.profile.reset({
          name: user.name,
          lastname: user.lastname,
          email: user.email,
          imageUrl: user.imageUrl ?? '',
        });
      }),
    ),
  );
  protected readonly busy = signal<'profile' | 'password' | null>(null);
  protected readonly profileError = signal<ApiError | null>(null);
  protected readonly passwordError = signal<ApiError | null>(null);

  protected saveProfile(): void {
    this.profile.markAllAsTouched();
    if (this.profile.invalid || this.busy()) {
      return;
    }
    this.busy.set('profile');
    this.profileError.set(null);
    this.api.updateMe(this.profile.getRawValue()).subscribe({
      next: (user) => {
        this.busy.set(null);
        this.user.set(user);
        this.auth.updateUser(user);
        this.profile.markAsPristine();
        this.toast.success('Compte mis à jour.');
      },
      error: (error: unknown) => {
        const failure = toApiError(error);
        this.busy.set(null);
        this.profileError.set(failure);
        applyServerErrors(this.profile, failure);
      },
    });
  }

  protected savePassword(): void {
    this.password.markAllAsTouched();
    const user = this.user.data();
    if (this.password.invalid || this.busy() || !user) {
      return;
    }
    const { currentPassword, newPassword } = this.password.getRawValue();
    this.busy.set('password');
    this.passwordError.set(null);
    this.api
      .updatePassword(user.id, { currentPassword, newPassword })
      // Le backend révoque toutes les sessions : on en rouvre une ici avec le nouveau mot de passe.
      .pipe(switchMap(() => this.auth.reopen({ email: user.email, password: newPassword })))
      .subscribe({
        next: () => {
          this.busy.set(null);
          this.password.reset();
          this.toast.success('Mot de passe changé. Vos autres appareils sont déconnectés.');
        },
        error: (error: unknown) => {
          const failure = toApiError(error);
          this.busy.set(null);
          this.passwordError.set(failure);
          applyServerErrors(this.password, failure);
        },
      });
  }

  protected async logoutEverywhere(): Promise<void> {
    const { confirmed } = await this.confirm.ask({
      title: 'Déconnecter tous vos appareils ?',
      message: 'Vous devrez vous reconnecter partout, y compris ici.',
      confirmLabel: 'Tout déconnecter',
    });
    if (confirmed) {
      this.auth.logoutEverywhere().subscribe({
        next: () => this.toast.success('Tous vos appareils sont déconnectés.'),
        error: (error: unknown) => this.toast.error(error),
      });
    }
  }
}
