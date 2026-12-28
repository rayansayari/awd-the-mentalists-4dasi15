import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, of, throwError } from 'rxjs';
import {
  RatingSummary,
  Review,
  ReviewCreateRequest,
  ReviewEligibility,
  ReviewUpdateRequest,
} from '../models';
import { toApiError } from '../utils/api-error';
import { API } from './api-base';

/**
 * Le review-service identifie l'appelant via le jeton JWT Keycloak
 * ajouté automatiquement par `authInterceptor` (`Authorization: Bearer ...`).
 */
@Injectable({ providedIn: 'root' })
export class ReviewApi {
  private readonly http = inject(HttpClient);

  create(request: ReviewCreateRequest): Observable<Review> {
    return this.http.post<Review>(API.reviews, request);
  }

  /** Avis publiés ; liste vide si le prestataire n'a jamais été noté (404 côté backend). */
  byProvider(providerId: number): Observable<Review[]> {
    return this.http
      .get<Review[]>(`${API.reviews}/provider/${providerId}`)
      .pipe(catchError((error: unknown) => orDefault<Review[]>(error, [])));
  }

  /** `null` si le prestataire n'a jamais été noté (404 côté backend). */
  summary(providerId: number): Observable<RatingSummary | null> {
    return this.http
      .get<RatingSummary>(`${API.reviews}/provider/${providerId}/summary`)
      .pipe(catchError((error: unknown) => orDefault<RatingSummary | null>(error, null)));
  }

  byClient(clientId: number): Observable<Review[]> {
    return this.http.get<Review[]>(`${API.reviews}/client/${clientId}`);
  }

  eligibility(bookingId: number): Observable<ReviewEligibility> {
    return this.http.get<ReviewEligibility>(`${API.reviews}/booking/${bookingId}/eligibility`);
  }

  update(id: number, request: ReviewUpdateRequest): Observable<Review> {
    return this.http.put<Review>(`${API.reviews}/${id}`, request);
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${API.reviews}/${id}`);
  }

  /** ADMIN. */
  hide(id: number): Observable<Review> {
    return this.http.patch<Review>(`${API.reviews}/${id}/hide`, {});
  }
}

function orDefault<T>(error: unknown, value: T): Observable<T> {
  return toApiError(error).status === 404 ? of(value) : throwError(() => error);
}
