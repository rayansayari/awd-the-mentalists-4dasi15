import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { ThemeService } from '../../core/services/theme.service';
import { Icon } from '../../shared/components/icon';
import { Logo } from '../shell/logo';

@Component({
  selector: 'app-public-layout',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Icon, Logo],
  template: `
    <header>
      <a class="brand" routerLink="/" aria-label="ServiceHub, accueil"><app-logo /></a>
      <nav aria-label="Menu principal">
        <a class="link" routerLink="/catalogue" routerLinkActive="active">Catalogue</a>
        <button
          type="button"
          class="icon-btn"
          [attr.aria-label]="theme.theme() === 'dark' ? 'Passer en mode clair' : 'Passer en mode sombre'"
          (click)="theme.toggle()"
        >
          <app-icon [name]="theme.theme() === 'dark' ? 'sun' : 'moon'" [size]="20" />
        </button>
        @if (auth.isLoggedIn()) {
          <a class="btn btn-small" [routerLink]="auth.homeUrl()">Mon espace</a>
        } @else {
          <a class="btn btn-quiet btn-small" routerLink="/connexion">Se connecter</a>
          <a class="btn btn-small join" routerLink="/inscription">Créer un compte</a>
        }
      </nav>
    </header>
    <main><router-outlet /></main>
    <footer>
      <app-logo />
      <p>Projet Angular et Spring Boot, équipe TheMentalists, 4DASI15, ESPRIT.</p>
    </footer>
  `,
  styleUrl: './public-layout.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PublicLayout {
  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(ThemeService);
}
