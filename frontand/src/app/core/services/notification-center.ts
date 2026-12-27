import { DOCUMENT, Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { AppNotification } from '../models';
import { AuthService } from './auth.service';
import { NotificationApi } from './notification-api';

const POLL_MS = 30_000;

/**
 * Notifications de l'utilisateur connecté, partagées par la cloche et la page.
 * Le backend n'a pas de canal temps réel : le compteur est relu toutes les 30 secondes,
 * seulement quand l'onglet est visible.
 */
@Injectable({ providedIn: 'root' })
export class NotificationCenter {
  private readonly api = inject(NotificationApi);
  private readonly auth = inject(AuthService);
  private readonly document = inject(DOCUMENT);
  private readonly userId = computed(() => this.auth.user()?.id ?? null);

  private readonly items = signal<AppNotification[] | null>(null);
  private readonly count = signal(0);
  readonly list = this.items.asReadonly();
  readonly unread = this.count.asReadonly();

  constructor() {
    effect((onCleanup) => {
      const userId = this.userId();
      untracked(() => {
        this.items.set(null);
        this.count.set(0);
      });
      if (userId === null) {
        return;
      }
      const tick = () => {
        if (this.document.visibilityState === 'visible') {
          this.poll(userId);
        }
      };
      tick();
      const timer = setInterval(tick, POLL_MS);
      this.document.addEventListener('visibilitychange', tick);
      onCleanup(() => {
        clearInterval(timer);
        this.document.removeEventListener('visibilitychange', tick);
      });
    });
  }

  load(): Observable<AppNotification[]> {
    return this.api.byUser(this.auth.userId()).pipe(tap((list) => this.apply(list)));
  }

  markRead(notification: AppNotification): Observable<AppNotification> {
    return this.api
      .markRead(notification.id)
      .pipe(tap((updated) => this.apply(this.replace(updated))));
  }

  markAllRead(): Observable<AppNotification[]> {
    return this.api.markAllRead(this.auth.userId()).pipe(
      tap((updated) => {
        const byId = new Map(updated.map((item) => [item.id, item]));
        this.apply((this.items() ?? []).map((item) => byId.get(item.id) ?? item));
      }),
    );
  }

  remove(notification: AppNotification): Observable<void> {
    return this.api
      .delete(notification.id)
      .pipe(tap(() => this.apply((this.items() ?? []).filter((item) => item.id !== notification.id))));
  }

  private poll(userId: number): void {
    this.api.unreadCount(userId).subscribe({
      next: ({ unreadCount }) => {
        if (userId !== this.userId()) {
          return;
        }
        const changed = unreadCount !== this.count();
        this.count.set(unreadCount);
        if (changed && this.items() !== null) {
          this.load().subscribe({ error: () => undefined });
        }
      },
      // Un compteur en retard ne mérite pas de message : le prochain passage le corrige.
      error: () => undefined,
    });
  }

  private replace(updated: AppNotification): AppNotification[] {
    return (this.items() ?? []).map((item) => (item.id === updated.id ? updated : item));
  }

  private apply(list: AppNotification[]): void {
    this.items.set(list);
    this.count.set(list.filter((item) => item.status !== 'READ').length);
  }
}
