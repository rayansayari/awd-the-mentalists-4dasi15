import { ChangeDetectionStrategy, Component } from '@angular/core';
import { NavItem, Shell } from '../shell/shell';

@Component({
  selector: 'app-admin-layout',
  imports: [Shell],
  template: `<app-shell space="admin" spaceLabel="Administration" root="/admin" [nav]="nav" />`,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AdminLayout {
  protected readonly nav: NavItem[] = [
    { label: 'Tableau de bord', icon: 'dashboard', link: '/admin', exact: true },
    { label: 'Utilisateurs', icon: 'users', link: '/admin/utilisateurs' },
    { label: 'Prestataires', icon: 'briefcase', link: '/admin/prestataires' },
    { label: 'Services', icon: 'wrench', link: '/admin/services' },
    { label: 'Catégories', icon: 'tag', link: '/admin/categories' },
    { label: 'Compétences', icon: 'shield', link: '/admin/competences' },
    { label: 'Réservations', icon: 'calendar', link: '/admin/reservations' },
    { label: 'Paiements', icon: 'credit-card', link: '/admin/paiements' },
    { label: 'Avis', icon: 'star', link: '/admin/avis' },
    { label: 'Envois', icon: 'send', link: '/admin/envois' },
    { label: 'Mes notifications', icon: 'bell', link: '/admin/notifications' },
    { label: 'Mon compte', icon: 'user', link: '/admin/profil' },
  ];
}
