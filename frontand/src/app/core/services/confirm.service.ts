import { Injectable, signal } from '@angular/core';

export interface ConfirmOptions {
  title: string;
  message: string;
  confirmLabel: string;
  danger?: boolean;
  /** Affiche un champ facultatif (motif d'annulation, de remboursement…). */
  reasonLabel?: string;
}

export interface ConfirmResult {
  confirmed: boolean;
  reason: string;
}

@Injectable({ providedIn: 'root' })
export class ConfirmService {
  private readonly current = signal<ConfirmOptions | null>(null);
  private resolve: ((result: ConfirmResult) => void) | null = null;
  readonly options = this.current.asReadonly();

  ask(options: ConfirmOptions): Promise<ConfirmResult> {
    this.answer({ confirmed: false, reason: '' });
    this.current.set(options);
    return new Promise((resolve) => (this.resolve = resolve));
  }

  answer(result: ConfirmResult): void {
    this.current.set(null);
    this.resolve?.(result);
    this.resolve = null;
  }
}
