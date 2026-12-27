import { ChangeDetectionStrategy, Component, computed, forwardRef, input, signal } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';
import { Icon } from './icon';

const SCALE = [1, 2, 3, 4, 5];

/** Note en lecture seule. */
@Component({
  selector: 'app-stars',
  imports: [Icon],
  template: `
    @for (step of scale; track step) {
      <app-icon name="star" [size]="size()" [class.on]="step <= rounded()" />
    }
    <span class="sr-only">{{ value() }} sur 5</span>
  `,
  styles: `
    :host {
      display: inline-flex;
      gap: 1px;
    }
    app-icon {
      color: var(--line-strong);
    }
    .on {
      color: var(--star);
    }
    .on ::ng-deep svg {
      fill: currentColor;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Stars {
  readonly value = input.required<number>();
  readonly size = input(16);
  protected readonly scale = SCALE;
  protected readonly rounded = computed(() => Math.round(this.value()));
}

const WORDS = ['', 'Très déçu', 'Déçu', 'Correct', 'Satisfait', 'Très satisfait'];

/** Saisie d'une note de 1 à 5, au clavier (flèches) comme à la souris. */
@Component({
  selector: 'app-stars-input',
  imports: [Icon],
  template: `
    <fieldset (mouseleave)="hovered.set(0)">
      <legend class="sr-only">Note</legend>
      @for (step of scale; track step) {
        <label [class.on]="step <= shown()" (mouseenter)="hovered.set(step)">
          <input
            type="radio"
            [name]="name"
            class="sr-only"
            [value]="step"
            [checked]="step === value()"
            [disabled]="disabled()"
            (change)="choose(step)"
            (blur)="touched()"
          />
          <app-icon name="star" [size]="30" />
          <span class="sr-only">{{ step }} sur 5, {{ words[step] }}</span>
        </label>
      }
      <span class="word" aria-hidden="true">{{ words[shown()] || 'Choisissez une note' }}</span>
    </fieldset>
  `,
  styles: `
    fieldset {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      border: 0;
      padding: 0;
      margin: 0;
    }
    label {
      padding: 0.25rem;
      cursor: pointer;
      color: var(--line-strong);
      border-radius: 8px;
      transition: transform 0.15s, color 0.15s;
    }
    label:hover {
      transform: scale(1.12);
    }
    label:has(:focus-visible) {
      outline: 2px solid var(--primary);
    }
    .on {
      color: var(--star);
    }
    .on ::ng-deep svg {
      fill: currentColor;
    }
    .word {
      margin-inline-start: 0.6rem;
      color: var(--ink-2);
    }
  `,
  providers: [
    { provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => StarsInput), multi: true },
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class StarsInput implements ControlValueAccessor {
  private static nextId = 0;
  protected readonly name = `stars-${StarsInput.nextId++}`;
  protected readonly scale = SCALE;
  protected readonly words = WORDS;
  protected readonly value = signal(0);
  protected readonly hovered = signal(0);
  protected readonly disabled = signal(false);
  protected readonly shown = computed(() => this.hovered() || this.value());
  private changed: (value: number) => void = () => undefined;
  protected touched: () => void = () => undefined;

  protected choose(step: number): void {
    this.value.set(step);
    this.changed(step);
    this.touched();
  }

  writeValue(value: number | null): void {
    this.value.set(value ?? 0);
  }
  registerOnChange(fn: (value: number) => void): void {
    this.changed = fn;
  }
  registerOnTouched(fn: () => void): void {
    this.touched = fn;
  }
  setDisabledState(disabled: boolean): void {
    this.disabled.set(disabled);
  }
}
