import { ChangeDetectionStrategy, Component, computed, input, signal, effect } from '@angular/core';
import { AbstractControl } from '@angular/forms';

const MESSAGES: Record<string, (detail: any) => string> = {
  required: () => 'Ce champ est obligatoire.',
  email: () => "L'adresse e-mail n'est pas valide.",
  minlength: (detail) => `Au moins ${detail.requiredLength} caractères.`,
  maxlength: (detail) => `${detail.requiredLength} caractères au plus.`,
  min: (detail) => `La valeur doit être d'au moins ${detail.min}.`,
  max: (detail) => `La valeur ne peut pas dépasser ${detail.max}.`,
  pattern: () => "Le format n'est pas valide.",
  mismatch: () => 'Les deux mots de passe sont différents.',
  timeOrder: () => "L'heure de fin doit être après l'heure de début.",
  server: (detail) => String(detail),
};

/** Message d'erreur d'un champ (ou d'un groupe), affiché une fois le champ quitté. */
@Component({
  selector: 'app-field-error',
  template: `@if (message()) {
    <span class="field-error">{{ message() }}</span>
  }`,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class FieldError {
  readonly control = input.required<AbstractControl>();
  private readonly tick = signal(0);

  constructor() {
    effect((onCleanup) => {
      const subscription = this.control().events.subscribe(() => this.tick.update((count) => count + 1));
      onCleanup(() => subscription.unsubscribe());
    });
  }

  protected readonly message = computed(() => {
    this.tick();
    const control = this.control();
    if (!control.touched || !control.errors) {
      return '';
    }
    const [key, detail] = Object.entries(control.errors)[0];
    return MESSAGES[key]?.(detail) ?? "Cette valeur n'est pas valide.";
  });
}
