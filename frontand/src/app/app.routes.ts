import { Routes } from '@angular/router';
import { guestGuard, roleGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  {
    path: 'client',
    canActivate: [roleGuard('CLIENT')],
    loadChildren: () => import('./layouts/client-layout/client.routes'),
  },
  {
    path: 'prestataire',
    canActivate: [roleGuard('PROVIDER')],
    loadChildren: () => import('./layouts/provider-layout/provider.routes'),
  },
  {
    path: 'admin',
    canActivate: [roleGuard('ADMIN')],
    loadChildren: () => import('./layouts/admin-layout/admin.routes'),
  },
  {
    path: '',
    loadComponent: () => import('./layouts/public-layout/public-layout').then((m) => m.PublicLayout),
    children: [
      {
        path: '',
        pathMatch: 'full',
        loadComponent: () => import('./features/home/home').then((m) => m.Home),
      },
      {
        path: 'catalogue',
        title: 'Catalogue',
        loadComponent: () => import('./features/services/service-list').then((m) => m.ServiceList),
      },
      {
        path: 'catalogue/:id',
        title: 'Service',
        loadComponent: () => import('./features/services/service-detail').then((m) => m.ServiceDetail),
      },
      {
        path: 'connexion',
        title: 'Connexion',
        canActivate: [guestGuard],
        loadComponent: () => import('./features/auth/login').then((m) => m.Login),
      },
      {
        path: 'inscription',
        title: 'Créer un compte',
        canActivate: [guestGuard],
        loadComponent: () => import('./features/auth/register').then((m) => m.Register),
      },
      {
        path: 'acces-refuse',
        title: 'Accès refusé',
        data: { status: 403 },
        loadComponent: () => import('./features/errors/error-page').then((m) => m.ErrorPage),
      },
      {
        path: '**',
        title: 'Page introuvable',
        data: { status: 404 },
        loadComponent: () => import('./features/errors/error-page').then((m) => m.ErrorPage),
      },
    ],
  },
];
