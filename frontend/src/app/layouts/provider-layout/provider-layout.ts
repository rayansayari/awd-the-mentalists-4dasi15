import { ChangeDetectionStrategy, Component } from '@angular/core';
import { NavItem, Shell } from '../shell/shell';

@Component({
  selector: 'app-provider-layout',
  imports: [Shell],
  template: `<app-shell space="provider" spaceLabel="Espace prestataire" root="/prestataire" [nav]="nav" />`,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProviderLayout {
  protected readonly nav: NavItem[] = [
    { label: 'Tableau de bord', icon: 'dashboard', link: '/prestataire', exact: true },
    { label: 'Réservations', icon: 'inbox', link: '/prestataire/reservations' },
    { label: 'Planning', icon: 'calendar-days', link: '/prestataire/planning' },
    { label: 'Ma fiche', icon: 'briefcase', link: '/prestataire/fiche' },
    { label: 'Avis reçus', icon: 'star', link: '/prestataire/avis' },
    { label: 'Notifications', icon: 'bell', link: '/prestataire/notifications' },
    { label: 'Mon compte', icon: 'user', link: '/prestataire/profil' },
  ];
}
