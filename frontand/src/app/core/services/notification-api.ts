import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, of, throwError } from 'rxjs';
import { AppNotification, SendNotificationRequest, UnreadCount } from '../models';
import { toApiError } from '../utils/api-error';
import { API } from './api-base';

@Injectable({ providedIn: 'root' })
export class NotificationApi {
  private readonly http = inject(HttpClient);

  /** De la plus récente à la plus ancienne ; liste vide si aucune (404 côté backend). */
  byUser(userId: number): Observable<AppNotification[]> {
    return this.http
      .get<AppNotification[]>(`${API.notifications}/user/${userId}`)
      .pipe(catchError((error: unknown) => (toApiError(error).status === 404 ? of([]) : throwError(() => error))));
  }

  unreadCount(userId: number): Observable<UnreadCount> {
    return this.http.get<UnreadCount>(`${API.notifications}/user/${userId}/unread-count`);
  }

  markRead(id: number): Observable<AppNotification> {
    return this.http.patch<AppNotification>(`${API.notifications}/${id}/read`, {});
  }

  markAllRead(userId: number): Observable<AppNotification[]> {
    return this.http.patch<AppNotification[]>(`${API.notifications}/user/${userId}/read-all`, {});
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${API.notifications}/${id}`);
  }

  /** ADMIN. */
  list(): Observable<AppNotification[]> {
    return this.http.get<AppNotification[]>(API.notifications);
  }

  /** ADMIN. */
  send(request: SendNotificationRequest): Observable<AppNotification> {
    return this.http.post<AppNotification>(`${API.notifications}/send`, request);
  }
}
