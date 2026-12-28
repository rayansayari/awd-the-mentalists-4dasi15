import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { Role } from '../models';
import { AuthService } from '../services/auth.service';

/** Demande d'être connecté ; revient à la page voulue après la connexion. */
export const authGuard: CanActivateFn = (_route, state) =>
  inject(AuthService).isLoggedIn() ||
  inject(Router).createUrlTree(['/connexion'], { queryParams: { retour: state.url } });

/** Réserve un espace à un rôle. Le backend reste le seul juge des droits sur les données. */
export const roleGuard =
  (...roles: Role[]): CanActivateFn =>
  (route, state) => {
    const auth = inject(AuthService);
    const router = inject(Router);
    if (!auth.isLoggedIn()) {
      return router.createUrlTree(['/connexion'], { queryParams: { retour: state.url } });
    }
    const role = auth.role();
    return (role !== null && roles.includes(role)) || router.createUrlTree(['/acces-refuse']);
  };

/** Connexion et inscription : inutiles quand on est déjà connecté. */
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  return !auth.isLoggedIn() || inject(Router).parseUrl(auth.homeUrl());
};
