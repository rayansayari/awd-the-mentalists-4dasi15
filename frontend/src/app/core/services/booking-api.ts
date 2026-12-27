import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Booking, BookingCreateRequest, BookingStatus, BookingUpdateRequest } from '../models';
import { API } from './api-base';

@Injectable({ providedIn: 'root' })
export class BookingApi {
  private readonly http = inject(HttpClient);

  create(request: BookingCreateRequest): Observable<Booking> {
    return this.http.post<Booking>(API.bookings, request);
  }

  /** ADMIN. */
  list(): Observable<Booking[]> {
    return this.http.get<Booking[]>(API.bookings);
  }

  get(id: number): Observable<Booking> {
    return this.http.get<Booking>(`${API.bookings}/${id}`);
  }

  byClient(clientId: number): Observable<Booking[]> {
    return this.http.get<Booking[]>(`${API.bookings}/client/${clientId}`);
  }

  /** `providerId` est l'identifiant de la fiche prestataire. */
  byProvider(providerId: number): Observable<Booking[]> {
    return this.http.get<Booking[]>(`${API.bookings}/provider/${providerId}`);
  }

  /** Réservations non annulées du prestataire, dans l'ordre du calendrier. */
  providerPlanning(providerId: number): Observable<Booking[]> {
    return this.http.get<Booking[]>(`${API.bookings}/provider/${providerId}/planning`);
  }

  update(id: number, request: BookingUpdateRequest): Observable<Booking> {
    return this.http.put<Booking>(`${API.bookings}/${id}`, request);
  }

  /** Change le statut sans toucher au créneau (le backend exige la date et les heures). */
  changeStatus(booking: Booking, status: BookingStatus): Observable<Booking> {
    const { bookingDate, startTime, endTime } = booking;
    return this.update(booking.id, { bookingDate, startTime, endTime, status });
  }

  cancel(id: number, reason?: string): Observable<Booking> {
    return this.http.patch<Booking>(`${API.bookings}/${id}/cancel`, reason ? { reason } : {});
  }

  complete(id: number): Observable<Booking> {
    return this.http.patch<Booking>(`${API.bookings}/${id}/complete`, {});
  }
}
