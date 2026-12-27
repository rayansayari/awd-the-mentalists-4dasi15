import { Routes } from '@angular/router';
import { ProviderLayout } from './provider-layout';

const routes: Routes = [
  {
    path: '',
    component: ProviderLayout,
    children: [
      {
        path: '',
        pathMatch: 'full',
        title: 'Tableau de bord',
        loadComponent: () =>
          import('../../features/dashboard/provider-dashboard').then((m) => m.ProviderDashboard),
      },
      {
        path: 'reservations',
        title: 'Réservations',
        loadComponent: () => import('../../features/bookings/booking-list').then((m) => m.BookingList),
      },
      {
        path: 'reservations/:id',
        title: 'Réservation',
        loadComponent: () => import('../../features/bookings/booking-detail').then((m) => m.BookingDetail),
      },
      {
        path: 'planning',
        title: 'Planning',
        loadComponent: () => import('../../features/bookings/planning').then((m) => m.Planning),
      },
      {
        path: 'fiche',
        title: 'Ma fiche',
        loadComponent: () => import('../../features/providers/my-profile').then((m) => m.MyProfile),
      },
      {
        path: 'avis',
        title: 'Avis reçus',
        loadComponent: () => import('../../features/reviews/received-reviews').then((m) => m.ReceivedReviews),
      },
      {
        path: 'notifications',
        title: 'Notifications',
        loadComponent: () =>
          import('../../features/notifications/notification-list').then((m) => m.NotificationList),
      },
      {
        path: 'profil',
        title: 'Mon compte',
        loadComponent: () => import('../../features/users/account').then((m) => m.Account),
      },
      {
        path: '**',
        title: 'Page introuvable',
        data: { status: 404 },
        loadComponent: () => import('../../features/errors/error-page').then((m) => m.ErrorPage),
      },
    ],
  },
];
export default routes;
