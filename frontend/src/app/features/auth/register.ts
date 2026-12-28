import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { RegisterRequest } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { ApiError, toApiError } from '../../core/utils/api-error';
import { applyServerErrors, matchValidator, notBlank } from '../../core/utils/forms';
import { FieldError } from '../../shared/components/field-error';

@Component({
  selector: 'app-register',
  imports: [ReactiveFormsModule, RouterLink, FieldError],
  templateUrl: './register.html',
  styleUrl: './auth.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Register implements OnInit {
  /** `?role=prestataire` présélectionne le type de compte. */
  readonly role = input<string>();

  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly busy = signal(false);
  protected readonly error = signal<ApiError | null>(null);

  protected readonly form = inject(NonNullableFormBuilder).group(
    {
      role: 'CLIENT' as RegisterRequest['role'],
      name: ['', [Validators.required, notBlank, Validators.maxLength(100)]],
      lastname: ['', [Validators.required, notBlank, Validators.maxLength(100)]],
      email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
      password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(100)]],
      confirmation: ['', Validators.required],
    },
    { validators: matchValidator('password', 'confirmation') },
  );

  ngOnInit(): void {
    if (this.role() === 'prestataire') {
      this.form.controls.role.setValue('PROVIDER');
    }
  }

  protected submit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    const { role, name, lastname, email, password } = this.form.getRawValue();
    this.auth.register({ role, name, lastname, email, password }).subscribe({
      next: () => void this.router.navigateByUrl(role === 'PROVIDER' ? '/prestataire/fiche' : '/client'),
      error: (error: unknown) => {
        const failure = toApiError(error);
        this.busy.set(false);
        this.error.set(failure);
        applyServerErrors(this.form, failure);
      },
    });
  }
}
