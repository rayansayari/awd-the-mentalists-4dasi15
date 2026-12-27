import { AbstractControl, FormGroup, ValidationErrors, ValidatorFn } from '@angular/forms';
import { ApiError } from './api-error';

/** Reporte les erreurs de validation du backend sur les champs du même nom. */
export function applyServerErrors(form: FormGroup, error: ApiError): void {
  for (const [field, message] of Object.entries(error.fields)) {
    const control = form.get(field);
    control?.setErrors({ server: message });
    control?.markAsTouched();
  }
}

export const matchValidator =
  (first: string, second: string): ValidatorFn =>
  (group: AbstractControl): ValidationErrors | null => {
    const a = group.get(first)?.value;
    const b = group.get(second)?.value;
    return a && b && a !== b ? { mismatch: true } : null;
  };

/** Refuse un texte fait uniquement d'espaces, comme `@NotBlank`. */
export const notBlank: ValidatorFn = (control) =>
  typeof control.value === 'string' && control.value.length > 0 && !control.value.trim()
    ? { required: true }
    : null;

export const startBeforeEnd: ValidatorFn = (group) => {
  const start = group.get('startTime')?.value as string | undefined;
  const end = group.get('endTime')?.value as string | undefined;
  return start && end && start >= end ? { timeOrder: true } : null;
};

/** Chaîne vide → null, pour les champs facultatifs. */
export const orNull = (value: string | null | undefined): string | null => value?.trim() || null;
