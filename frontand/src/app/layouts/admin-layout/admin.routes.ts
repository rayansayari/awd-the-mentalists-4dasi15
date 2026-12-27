import { Routes } from '@angular/router';
import { AdminLayout } from './admin-layout';

const routes: Routes = [
  {
    path: '',
    component: AdminLayout,
    children: [
      {
        path: '',
        pathMatch: 'full',
        title: 'Tableau de bord',
        loadComponent: () => import('../../features/dashboard/admin-dashboard').then((m) => m.AdminDashboard),
      },
      {
        path: 'utilisateurs',
        title: 'Utilisateurs',
        loadComponent: () => import('../../features/users/user-admin').then((m) => m.UserAdmin),
      },
      {
        path: 'prestataires',
        title: 'Prestataires',
        loadComponent: () => import('../../features/providers/provider-admin').then((m) => m.ProviderAdmin),
      },
      {
        path: 'prestataires/:id',
        title: 'Fiche prestataire',
        loadComponent: () =>
          import('../../features/providers/provider-admin-detail').then((m) => m.ProviderAdminDetail),
      },
      {
        path: 'services',
        title: 'Services',
        loadComponent: () => import('../../features/services/service-admin').then((m) => m.ServiceAdmin),
      },
      {
        path: 'categories',
        title: 'Catégories',
        loadComponent: () => import('../../features/services/category-admin').then((m) => m.CategoryAdmin),
      },
      {
        path: 'competences',
        title: 'Compétences',
        loadComponent: () => import('../../features/providers/skill-admin').then((m) => m.SkillAdmin),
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
        path: 'paiements',
        title: 'Paiements',
        loadComponent: () => import('../../features/payments/payment-list').then((m) => m.PaymentList),
      },
      {
        path: 'paiements/:id',
        title: 'Paiement',
        loadComponent: () => import('../../features/payments/payment-detail').then((m) => m.PaymentDetail),
      },
      {
        path: 'avis',
        title: 'Avis',
        loadComponent: () => import('../../features/reviews/review-admin').then((m) => m.ReviewAdmin),
      },
      {
        path: 'envois',
        title: 'Envois',
        loadComponent: () =>
          import('../../features/notifications/notification-admin').then((m) => m.NotificationAdmin),
      },
      {
        path: 'notifications',
        title: 'Mes notifications',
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
