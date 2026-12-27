import { ChangeDetectionStrategy, Component } from '@angular/core';
import { NavItem, Shell } from '../shell/shell';

@Component({
  selector: 'app-client-layout',
  imports: [Shell],
  template: `<app-shell space="client" spaceLabel="Espace client" root="/client" [nav]="nav" />`,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClientLayout {
  protected readonly nav: NavItem[] = [
    { label: 'Tableau de bord', icon: 'dashboard', link: '/client', exact: true },
    { label: 'Catalogue', icon: 'wrench', link: '/client/catalogue' },
    { label: 'Prestataires', icon: 'users', link: '/client/prestataires' },
    { label: 'Mes réservations', icon: 'calendar', link: '/client/reservations' },
    { label: 'Mes paiements', icon: 'credit-card', link: '/client/paiements' },
    { label: 'Mes avis', icon: 'star', link: '/client/avis' },
    { label: 'Notifications', icon: 'bell', link: '/client/notifications' },
    { label: 'Mon compte', icon: 'user', link: '/client/profil' },
  ];
}
