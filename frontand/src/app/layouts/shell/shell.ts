import { ChangeDetectionStrategy, Component, DestroyRef, HostListener, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationStart, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { ThemeService } from '../../core/services/theme.service';
import { NotificationBell } from '../../features/notifications/notification-bell';
import { Avatar } from '../../shared/components/avatar';
import { Icon, IconName } from '../../shared/components/icon';
import { Logo } from './logo';

export interface NavItem {
  label: string;
  icon: IconName;
  link: string;
  exact?: boolean;
}

/** Cadre commun aux trois espaces : barre latérale, barre du haut, contenu. */
@Component({
  selector: 'app-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive, Icon, Avatar, Logo, NotificationBell],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
  host: { '[attr.data-space]': 'space()' },
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Shell {
  readonly space = input.required<'client' | 'provider' | 'admin'>();
  readonly spaceLabel = input.required<string>();
  readonly root = input.required<string>();
  readonly nav = input.required<NavItem[]>();

  protected readonly auth = inject(AuthService);
  protected readonly theme = inject(ThemeService);
  protected readonly menuOpen = signal(false);
  protected readonly userOpen = signal(false);

  constructor() {
    inject(Router)
      .events.pipe(takeUntilDestroyed(inject(DestroyRef)))
      .subscribe((event) => {
        if (event instanceof NavigationStart) {
          this.closeAll();
        }
      });
  }

  @HostListener('document:keydown.escape')
  protected closeAll(): void {
    this.menuOpen.set(false);
    this.userOpen.set(false);
  }
}
