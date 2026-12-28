import { Injectable, signal } from '@angular/core';
import { toApiError } from '../utils/api-error';

export type ToastTone = 'ok' | 'danger' | 'info';

export interface Toast {
  id: number;
  tone: ToastTone;
  message: string;
}

const DURATION_MS: Record<ToastTone, number> = { ok: 4500, info: 6000, danger: 9000 };

@Injectable({ providedIn: 'root' })
export class ToastService {
  private nextId = 1;
  private readonly items = signal<Toast[]>([]);
  readonly toasts = this.items.asReadonly();

  success(message: string): void {
    this.push('ok', message);
  }

  info(message: string): void {
    this.push('info', message);
  }

  /** Accepte une erreur HTTP ou un message déjà rédigé. */
  error(error: unknown): void {
    this.push('danger', typeof error === 'string' ? error : toApiError(error).message);
  }

  dismiss(id: number): void {
    this.items.update((items) => items.filter((toast) => toast.id !== id));
  }

  private push(tone: ToastTone, message: string): void {
    // Plusieurs requêtes qui échouent ensemble ne donnent qu'un seul message.
    if (this.items().some((toast) => toast.message === message)) {
      return;
    }
    const id = this.nextId++;
    this.items.update((items) => [...items.slice(-3), { id, tone, message }]);
    setTimeout(() => this.dismiss(id), DURATION_MS[tone]);
  }
}
