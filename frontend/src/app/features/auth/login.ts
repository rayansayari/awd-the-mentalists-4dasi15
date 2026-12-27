import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { ApiError, toApiError } from '../../core/utils/api-error';
import { applyServerErrors } from '../../core/utils/forms';
import { FieldError } from '../../shared/components/field-error';
import { Icon } from '../../shared/components/icon';

@Component({
  selector: 'app-login',
  imports: [ReactiveFormsModule, RouterLink, FieldError, Icon],
  templateUrl: './login.html',
  styleUrl: './auth.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Login {
  /** Page demandée avant la connexion (`?retour=`). */
  readonly retour = input<string>();

  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly showPassword = signal(false);
  protected readonly busy = signal(false);
  protected readonly error = signal<ApiError | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
    remember: false,
  });

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    const { remember, ...credentials } = this.form.getRawValue();
    this.auth.login(credentials, remember).subscribe({
      next: () => void this.router.navigateByUrl(this.target()),
      error: (error: unknown) => {
        const failure = toApiError(error);
        this.busy.set(false);
        this.error.set(failure);
        applyServerErrors(this.form, failure);
      },
    });
  }

  /** Ne suit que les adresses internes ouvertes au rôle connecté. */
  private target(): string {
    const home = this.auth.homeUrl();
    const wanted = this.retour() ?? '';
    return wanted === home || wanted.startsWith(`${home}/`) ? wanted : home;
  }
}
