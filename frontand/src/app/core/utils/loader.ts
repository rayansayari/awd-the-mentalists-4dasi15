import { DestroyRef, Signal, WritableSignal, inject, signal } from '@angular/core';
import { Observable, Subscription } from 'rxjs';
import { ApiError, toApiError } from './api-error';

/** Chargement d'une donnée avec ses trois états (en cours, prête, en erreur), lisibles comme des signaux. */
export class Loader<T> {
  private readonly value: WritableSignal<T | null> = signal(null);
  private readonly pending = signal(true);
  private readonly failure = signal<ApiError | null>(null);
  private subscription?: Subscription;

  readonly data: Signal<T | null> = this.value.asReadonly();
  readonly loading: Signal<boolean> = this.pending.asReadonly();
  readonly error: Signal<ApiError | null> = this.failure.asReadonly();

  constructor(
    private readonly source: () => Observable<T>,
    destroyRef: DestroyRef,
  ) {
    destroyRef.onDestroy(() => this.subscription?.unsubscribe());
  }

  /** Lance ou relance la requête ; la donnée précédente reste visible pendant ce temps. */
  load(): void {
    this.subscription?.unsubscribe();
    this.pending.set(true);
    this.failure.set(null);
    this.subscription = this.source().subscribe({
      next: (data) => {
        this.value.set(data);
        this.pending.set(false);
      },
      error: (error: unknown) => {
        this.failure.set(toApiError(error));
        this.pending.set(false);
      },
    });
  }

  /** Vide la donnée avant de recharger (changement d'identifiant). */
  reset(): void {
    this.value.set(null);
    this.load();
  }

  set(data: T): void {
    this.value.set(data);
  }

  update(change: (data: T) => T): void {
    this.value.update((data) => (data === null ? data : change(data)));
  }
}

/** À appeler dans un contexte d'injection. `auto: false` pour attendre un paramètre de route. */
export function loader<T>(source: () => Observable<T>, options: { auto?: boolean } = {}): Loader<T> {
  const instance = new Loader(source, inject(DestroyRef));
  if (options.auto !== false) {
    instance.load();
  }
  return instance;
}
