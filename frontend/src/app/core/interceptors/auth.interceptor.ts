import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, switchMap, throwError } from 'rxjs';
import { API, GATEWAY_URL } from '../services/api-base';
import { AuthService } from '../services/auth.service';
import { toApiError } from '../utils/api-error';
import { isJwtExpired } from '../utils/jwt';

/** Points d'entrée publics : ils portent leurs propres identifiants dans le corps. */
const WITHOUT_TOKEN = ['login', 'register', 'refresh', 'logout'].map((path) => `${API.auth}/${path}`);
const EXPIRY_MARGIN_S = 15;

/**
 * Ajoute `Authorization: Bearer` aux requêtes vers la Gateway. Un jeton périmé (15 minutes) est
 * renouvelé avant l'envoi, ou une seule fois après un 401 ; si le renouvellement est refusé,
 * la session est fermée.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const token = auth.accessToken();
  if (!token || !request.url.startsWith(`${GATEWAY_URL}/`) || WITHOUT_TOKEN.includes(request.url)) {
    return next(request);
  }

  const renewAndSend = () =>
    auth.refresh().pipe(
      catchError((error: unknown) => {
        const status = toApiError(error).status;
        if (status === 400 || status === 401) {
          auth.expire();
        }
        return throwError(() => error);
      }),
      switchMap((session) => next(withToken(request, session.accessToken))),
    );

  if (isJwtExpired(token, EXPIRY_MARGIN_S)) {
    return renewAndSend();
  }
  return next(withToken(request, token)).pipe(
    catchError((error: unknown) =>
      error instanceof HttpErrorResponse && error.status === 401
        ? renewAndSend()
        : throwError(() => error),
    ),
  );
};

function withToken(request: HttpRequest<unknown>, token: string): HttpRequest<unknown> {
  return request.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
}
