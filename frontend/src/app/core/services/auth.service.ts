import { HttpClient } from '@angular/common/http';
import { DOCUMENT, Injectable, computed, effect, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, defer, finalize, firstValueFrom, from, map, shareReplay, tap } from 'rxjs';
import { AuthResponse, LoginRequest, RegisterRequest, Role, User } from '../models';
import { ApiError } from '../utils/api-error';
import { decodeJwt, isJwtExpired } from '../utils/jwt';
import { API } from './api-base';
import { ToastService } from './toast.service';
import { SESSION_KEY, Session, TokenStorage } from './token-storage';

const HOME: Record<Role, string> = {
  CLIENT: '/client',
  PROVIDER: '/prestataire',
  ADMIN: '/admin',
};

const SESSION_CHECK_MS = 5_000;
const AUTH_CHANNEL = 'servicehub.auth';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly storage = inject(TokenStorage);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  private readonly document = inject(DOCUMENT);

  private readonly session = signal<Session | null>(this.storage.read());
  private refreshing: Observable<Session> | null = null;
  private checkingSession = false;
  private readonly channel =
    typeof BroadcastChannel !== 'undefined' ? new BroadcastChannel(AUTH_CHANNEL) : null;

  readonly user = computed<User | null>(() => this.session()?.user ?? null);
  readonly accessToken = computed(() => this.session()?.accessToken ?? null);
  readonly isLoggedIn = computed(() => this.session() !== null);
  /** Le rôle vient du claim `role` (ou `realm_access.roles` de Keycloak) du jeton, celui que le backend contrôle. */
  readonly role = computed<Role | null>(() => {
    const session = this.session();
    if (!session) {
      return null;
    }
    const claims = decodeJwt(session.accessToken);
    if (claims?.role) {
      return claims.role;
    }
    const realmRoles = claims?.realm_access?.roles ?? [];
    for (const candidate of ['ADMIN', 'PROVIDER', 'CLIENT'] as const) {
      if (realmRoles.includes(candidate)) {
        return candidate;
      }
    }
    return null;
  });
  readonly homeUrl = computed(() => {
    const role = this.role();
    return role ? HOME[role] : '/';
  });

  constructor() {
    // Une connexion ou une déconnexion dans un autre onglet (localStorage) s'applique ici aussi.
    window.addEventListener('storage', (event) => {
      if (event.key === SESSION_KEY || event.key === null) {
        const wasLoggedIn = this.isLoggedIn();
        this.session.set(this.storage.read());
        if (wasLoggedIn && !this.isLoggedIn()) {
          void this.router.navigateByUrl('/connexion');
        }
      }
    });

    // Synchronise aussi « Déconnecter tous mes appareils » entre onglets utilisant sessionStorage.
    this.channel?.addEventListener('message', (event: MessageEvent<{ type?: string; userId?: number }>) => {
      if (event.data?.type === 'logout-all' && this.user()?.id === event.data.userId) {
        this.expire();
      }
    });

    // Détecte une révocation distante (ex. logout-all depuis un autre appareil ou navigateur)
    // même lorsque l'utilisateur ne clique pas dans cet onglet.
    effect((onCleanup) => {
      if (!this.isLoggedIn()) {
        return;
      }
      const verify = () => {
        if (this.document.visibilityState === 'visible') {
          this.verifySessionActive();
        }
      };
      const timer = setInterval(verify, SESSION_CHECK_MS);
      window.addEventListener('focus', verify);
      this.document.addEventListener('visibilitychange', verify);
      onCleanup(() => {
        clearInterval(timer);
        window.removeEventListener('focus', verify);
        this.document.removeEventListener('visibilitychange', verify);
      });
    });
  }

  /** Identifiant de l'utilisateur connecté ; à n'utiliser que derrière `authGuard`. */
  userId(): number {
    const id = this.user()?.id;
    if (id === undefined) {
      throw new ApiError(401, 'Votre session a expiré. Reconnectez-vous.');
    }
    return id;
  }

  login(request: LoginRequest, remember: boolean): Observable<User> {
    return this.http
      .post<AuthResponse>(`${API.auth}/login`, request)
      .pipe(map((response) => this.open(response, remember).user));
  }

  /** Nouvelle session pour l'utilisateur déjà connecté, au même endroit de stockage. */
  reopen(request: LoginRequest): Observable<User> {
    return this.http
      .post<AuthResponse>(`${API.auth}/login`, request)
      .pipe(map((response) => this.open(response).user));
  }

  register(request: RegisterRequest): Observable<User> {
    return this.http
      .post<AuthResponse>(`${API.auth}/register`, request)
      .pipe(map((response) => this.open(response, false).user));
  }

  /**
   * Échange le jeton de rafraîchissement. Le backend le révoque à chaque usage : les demandes
   * simultanées partagent donc le même appel, y compris entre onglets.
   */
  refresh(): Observable<Session> {
    this.refreshing ??= defer(() => from(withLock(() => this.rotate()))).pipe(
      finalize(() => (this.refreshing = null)),
      shareReplay(1),
    );
    return this.refreshing;
  }

  logout(): void {
    const refreshToken = this.session()?.refreshToken;
    this.clear();
    void this.router.navigateByUrl('/connexion');
    if (refreshToken) {
      // La session locale est déjà fermée : un échec ici n'empêche pas la déconnexion.
      this.http.post<void>(`${API.auth}/logout`, { refreshToken }).subscribe({ error: () => undefined });
    }
  }

  logoutEverywhere(): Observable<void> {
    const userId = this.user()?.id;
    return this.http.post<void>(`${API.auth}/logout-all`, {}).pipe(
      tap(() => {
        this.clear();
        if (userId !== undefined) {
          this.channel?.postMessage({ type: 'logout-all', userId });
        }
        void this.router.navigateByUrl('/connexion');
      }),
    );
  }

  /** Appelé quand le backend ne reconnaît plus la session. */
  expire(): void {
    if (!this.isLoggedIn()) {
      return;
    }
    const returnUrl = this.router.url;
    this.clear();
    this.toast.info('Votre session a expiré. Reconnectez-vous pour continuer.');
    void this.router.navigate(['/connexion'], { queryParams: { retour: returnUrl } });
  }

  updateUser(user: User): void {
    const session = this.session();
    if (session) {
      this.session.set(this.storage.write({ ...session, user }));
    }
  }

  private verifySessionActive(): void {
    if (!this.isLoggedIn() || this.checkingSession) {
      return;
    }
    this.checkingSession = true;
    this.http
      .get<User>(`${API.users}/me`)
      .pipe(finalize(() => (this.checkingSession = false)))
      .subscribe({ error: () => undefined });
  }

  private open(response: AuthResponse, remember?: boolean): Session {
    const session = this.storage.write(response, remember);
    this.session.set(session);
    return session;
  }

  private clear(): void {
    this.storage.clear();
    this.session.set(null);
  }

  private async rotate(): Promise<Session> {
    const stored = this.storage.read();
    if (!stored) {
      throw new ApiError(401, 'Votre session a expiré. Reconnectez-vous.');
    }
    // Un autre onglet vient de renouveler la session : on reprend ses jetons.
    if (stored.accessToken !== this.accessToken() && !isJwtExpired(stored.accessToken, 15)) {
      this.session.set(stored);
      return stored;
    }
    const response = await firstValueFrom(
      this.http.post<AuthResponse>(`${API.auth}/refresh`, { refreshToken: stored.refreshToken }),
    );
    // Déconnexion pendant l'appel : ne pas rouvrir la session.
    if (!this.storage.read()) {
      throw new ApiError(401, 'Votre session a expiré. Reconnectez-vous.');
    }
    return this.open(response);
  }
}

function withLock<T>(task: () => Promise<T>): Promise<T> {
  return navigator.locks
    ? (navigator.locks.request('servicehub.refresh', task) as Promise<T>)
    : task();
}
