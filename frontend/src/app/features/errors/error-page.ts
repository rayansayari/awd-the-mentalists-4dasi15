import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { EmptyState } from '../../shared/components/states';

@Component({
  selector: 'app-error-page',
  imports: [EmptyState, RouterLink],
  template: `
    <h1 class="sr-only">{{ text().title }}</h1>
    <app-empty [icon]="text().icon" [title]="text().title" [text]="text().message">
      <a class="btn" [routerLink]="auth.homeUrl()">{{ auth.isLoggedIn() ? 'Revenir à mon espace' : "Revenir à l'accueil" }}</a>
    </app-empty>
  `,
  styles: `
    :host {
      display: block;
      max-inline-size: 36rem;
      margin: 3rem auto;
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ErrorPage {
  /** Fourni par `data` de la route. */
  readonly status = input<number>(404);
  protected readonly auth = inject(AuthService);
  protected readonly text = computed(() =>
    this.status() === 403
      ? {
          icon: 'shield' as const,
          title: 'Cette page est réservée à un autre rôle',
          message: 'Votre compte ne donne pas accès à cet espace.',
        }
      : {
          icon: 'search' as const,
          title: "Cette page n'existe pas",
          message: "L'adresse est peut-être incomplète, ou la page a été déplacée.",
        },
  );
}
