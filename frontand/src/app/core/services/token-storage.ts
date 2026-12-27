import { Injectable } from '@angular/core';
import { AuthResponse, User } from '../models';

export interface Session {
  accessToken: string;
  refreshToken: string;
  user: User;
}

export const SESSION_KEY = 'servicehub.session';

/**
 * Garde la session dans `localStorage` (« Rester connecté ») ou dans `sessionStorage`
 * (oubliée à la fermeture de l'onglet).
 */
@Injectable({ providedIn: 'root' })
export class TokenStorage {
  read(): Session | null {
    return this.parse(localStorage) ?? this.parse(sessionStorage);
  }

  /** Sans `remember`, la session reste dans l'espace où elle se trouve déjà. */
  write(response: AuthResponse | Session, remember?: boolean): Session {
    const { accessToken, refreshToken, user } = response;
    const session: Session = { accessToken, refreshToken, user };
    const persistent = remember ?? localStorage.getItem(SESSION_KEY) !== null;
    this.clear();
    (persistent ? localStorage : sessionStorage).setItem(SESSION_KEY, JSON.stringify(session));
    return session;
  }

  clear(): void {
    localStorage.removeItem(SESSION_KEY);
    sessionStorage.removeItem(SESSION_KEY);
  }

  private parse(storage: Storage): Session | null {
    try {
      const session = JSON.parse(storage.getItem(SESSION_KEY) ?? 'null') as Session | null;
      return session?.accessToken && session.refreshToken && session.user ? session : null;
    } catch {
      return null;
    }
  }
}
