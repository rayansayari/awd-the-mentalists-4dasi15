import { DOCUMENT, Injectable, effect, inject, signal } from '@angular/core';

export type Theme = 'light' | 'dark';
const KEY = 'servicehub.theme';

/** Suit le thème du système tant que l'utilisateur n'a pas choisi. */
@Injectable({ providedIn: 'root' })
export class ThemeService {
  private readonly root = inject(DOCUMENT).documentElement;
  private readonly system = window.matchMedia?.('(prefers-color-scheme: dark)');
  readonly theme = signal<Theme>(this.initial());

  constructor() {
    effect(() => this.root.setAttribute('data-theme', this.theme()));
    this.system?.addEventListener('change', (event) => {
      if (!localStorage.getItem(KEY)) {
        this.theme.set(event.matches ? 'dark' : 'light');
      }
    });
  }

  toggle(): void {
    const next: Theme = this.theme() === 'dark' ? 'light' : 'dark';
    localStorage.setItem(KEY, next);
    this.theme.set(next);
  }

  private initial(): Theme {
    const saved = localStorage.getItem(KEY);
    return saved === 'light' || saved === 'dark' ? saved : this.system?.matches ? 'dark' : 'light';
  }
}
