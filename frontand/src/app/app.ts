import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ThemeService } from './core/services/theme.service';
import { ConfirmHost } from './shared/components/confirm-host';
import { ToastHost } from './shared/components/toast-host';

@Component({
  selector: 'app-root',
  imports: [RouterOutlet, ConfirmHost, ToastHost],
  template: `
    <router-outlet />
    <app-confirm-host />
    <app-toast-host />
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class App {
  constructor() {
    inject(ThemeService);
  }
}
