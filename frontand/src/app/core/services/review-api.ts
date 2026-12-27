import { HttpClient, HttpHeaders } from '@angular/common/http';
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
import { AuthService } from './auth.service';

/**
 * Le review-service identifie l'appelant par les en-têtes `X-User-Id` et `X-User-Role`.
 * Le jeton JWT est aussi envoyé (intercepteur) : le service le relaie au booking-service.
 */
@Injectable({ providedIn: 'root' })
export class ReviewApi {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);

  create(request: ReviewCreateRequest): Observable<Review> {
    return this.http.post<Review>(API.reviews, request, { headers: this.identity() });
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
    return this.http.get<Review[]>(`${API.reviews}/client/${clientId}`, { headers: this.identity() });
  }

  eligibility(bookingId: number): Observable<ReviewEligibility> {
    return this.http.get<ReviewEligibility>(`${API.reviews}/booking/${bookingId}/eligibility`, {
      headers: this.identity(),
    });
  }

  update(id: number, request: ReviewUpdateRequest): Observable<Review> {
    return this.http.put<Review>(`${API.reviews}/${id}`, request, { headers: this.identity() });
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${API.reviews}/${id}`, { headers: this.identity() });
  }

  /** ADMIN. */
  hide(id: number): Observable<Review> {
    return this.http.patch<Review>(`${API.reviews}/${id}/hide`, {}, { headers: this.identity() });
  }

  private identity(): HttpHeaders {
    return new HttpHeaders({
      'X-User-Id': String(this.auth.userId()),
      'X-User-Role': this.auth.role() ?? '',
    });
  }
}

function orDefault<T>(error: unknown, value: T): Observable<T> {
  return toApiError(error).status === 404 ? of(value) : throwError(() => error);
}
