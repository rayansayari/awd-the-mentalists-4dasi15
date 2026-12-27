import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, of, throwError } from 'rxjs';
import {
  Invoice,
  Payment,
  PaymentCreateRequest,
  PaymentUpdateRequest,
  Refund,
  RefundRequest,
} from '../models';
import { toApiError } from '../utils/api-error';
import { API } from './api-base';

@Injectable({ providedIn: 'root' })
export class PaymentApi {
  private readonly http = inject(HttpClient);

  /** 402 si le paiement est refusé, 409 s'il existe déjà. */
  pay(request: PaymentCreateRequest): Observable<Payment> {
    return this.http.post<Payment>(API.payments, request);
  }

  /** ADMIN. */
  list(): Observable<Payment[]> {
    return this.http.get<Payment[]>(API.payments);
  }

  get(id: number): Observable<Payment> {
    return this.http.get<Payment>(`${API.payments}/${id}`);
  }

  byClient(clientId: number): Observable<Payment[]> {
    return this.http.get<Payment[]>(`${API.payments}/client/${clientId}`);
  }

  /** `null` tant que la réservation n'a aucun paiement. */
  byBooking(bookingId: number): Observable<Payment | null> {
    return this.http.get<Payment>(`${API.payments}/booking/${bookingId}`).pipe(
      catchError((error: unknown) => (toApiError(error).status === 404 ? of(null) : throwError(() => error))),
    );
  }

  /** Seulement PENDING ou FAILED. */
  update(id: number, request: PaymentUpdateRequest): Observable<Payment> {
    return this.http.put<Payment>(`${API.payments}/${id}`, request);
  }

  /** Seulement PENDING ou FAILED. */
  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${API.payments}/${id}`);
  }

  refund(id: number, request: RefundRequest): Observable<Refund> {
    return this.http.post<Refund>(`${API.payments}/${id}/refund`, request);
  }

  refunds(id: number): Observable<Refund[]> {
    return this.http.get<Refund[]>(`${API.payments}/${id}/refunds`);
  }

  /** Seulement SUCCEEDED ou REFUNDED. */
  invoice(id: number): Observable<Invoice> {
    return this.http.get<Invoice>(`${API.payments}/${id}/invoice`);
  }
}
