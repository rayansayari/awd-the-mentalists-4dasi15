import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { Provider } from '../models';
import { ApiError, toApiError } from '../utils/api-error';
import { AuthService } from './auth.service';
import { ProviderApi } from './provider-api';

/** Fiche professionnelle du prestataire connecté (l'identifiant de la fiche diffère de celui de l'utilisateur). */
@Injectable({ providedIn: 'root' })
export class MyProvider {
  private readonly api = inject(ProviderApi);
  private readonly auth = inject(AuthService);
  private readonly providerUserId = computed(() =>
    this.auth.role() === 'PROVIDER' ? (this.auth.user()?.id ?? null) : null,
  );

  private readonly current = signal<Provider | null>(null);
  private readonly state = signal<'loading' | 'ready' | 'error'>('loading');
  private readonly failure = signal<ApiError | null>(null);

  readonly profile = this.current.asReadonly();
  readonly error = this.failure.asReadonly();
  readonly loading = computed(() => this.state() === 'loading');
  /** Vrai quand le compte n'a pas encore de fiche professionnelle. */
  readonly missing = computed(() => this.state() === 'ready' && this.current() === null);

  constructor() {
    effect(() => {
      if (this.providerUserId() !== null) {
        untracked(() => this.load());
      }
    });
  }

  load(): void {
    const userId = this.providerUserId();
    if (userId === null) {
      return;
    }
    this.current.set(null);
    this.failure.set(null);
    this.state.set('loading');
    this.api.byUser(userId).subscribe({
      next: (profile) => {
        if (userId === this.providerUserId()) {
          this.set(profile);
        }
      },
      error: (error: unknown) => {
        this.failure.set(toApiError(error));
        this.state.set('error');
      },
    });
  }

  create(): Observable<Provider> {
    return this.api.createForUser(this.auth.userId()).pipe(tap((profile) => this.set(profile)));
  }

  set(profile: Provider | null): void {
    this.current.set(profile);
    this.state.set('ready');
  }
}
