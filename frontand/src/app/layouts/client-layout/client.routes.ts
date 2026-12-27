import { Routes } from '@angular/router';
import { ClientLayout } from './client-layout';

const routes: Routes = [
  {
    path: '',
    component: ClientLayout,
    children: [
      {
        path: '',
        pathMatch: 'full',
        title: 'Tableau de bord',
        loadComponent: () => import('../../features/dashboard/client-dashboard').then((m) => m.ClientDashboard),
      },
      {
        path: 'catalogue',
        title: 'Catalogue',
        loadComponent: () => import('../../features/services/service-list').then((m) => m.ServiceList),
      },
      {
        path: 'catalogue/:id',
        title: 'Service',
        loadComponent: () => import('../../features/services/service-detail').then((m) => m.ServiceDetail),
      },
      {
        path: 'prestataires',
        title: 'Prestataires',
        loadComponent: () => import('../../features/providers/provider-list').then((m) => m.ProviderList),
      },
      {
        path: 'prestataires/:id',
        title: 'Prestataire',
        loadComponent: () => import('../../features/providers/provider-detail').then((m) => m.ProviderDetail),
      },
      {
        path: 'reserver/:serviceId',
        title: 'Réserver',
        loadComponent: () => import('../../features/bookings/booking-create').then((m) => m.BookingCreate),
      },
      {
        path: 'reservations',
        title: 'Mes réservations',
        loadComponent: () => import('../../features/bookings/booking-list').then((m) => m.BookingList),
      },
      {
        path: 'reservations/:id',
        title: 'Réservation',
        loadComponent: () => import('../../features/bookings/booking-detail').then((m) => m.BookingDetail),
      },
      {
        path: 'reservations/:id/payer',
        title: 'Payer',
        loadComponent: () => import('../../features/payments/payment-create').then((m) => m.PaymentCreate),
      },
      {
        path: 'paiements',
        title: 'Mes paiements',
        loadComponent: () => import('../../features/payments/payment-list').then((m) => m.PaymentList),
      },
      {
        path: 'paiements/:id',
        title: 'Paiement',
        loadComponent: () => import('../../features/payments/payment-detail').then((m) => m.PaymentDetail),
      },
      {
        path: 'avis',
        title: 'Mes avis',
        loadComponent: () => import('../../features/reviews/my-reviews').then((m) => m.MyReviews),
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
