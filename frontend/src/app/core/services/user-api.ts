import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Role, UpdatePasswordRequest, UpdateUserRequest, User } from '../models';
import { API } from './api-base';

@Injectable({ providedIn: 'root' })
export class UserApi {
  private readonly http = inject(HttpClient);

  me(): Observable<User> {
    return this.http.get<User>(`${API.users}/me`);
  }

  updateMe(request: UpdateUserRequest): Observable<User> {
    return this.http.put<User>(`${API.users}/me`, request);
  }

  updatePassword(id: number, request: UpdatePasswordRequest): Observable<void> {
    return this.http.put<void>(`${API.users}/${id}/password`, request);
  }

  /** ADMIN. */
  list(): Observable<User[]> {
    return this.http.get<User[]>(API.users);
  }

  /** ADMIN, ou l'utilisateur lui-même. */
  update(id: number, request: UpdateUserRequest): Observable<User> {
    return this.http.put<User>(`${API.users}/${id}`, request);
  }

  /** ADMIN. */
  changeRole(id: number, role: Role): Observable<User> {
    return this.http.patch<User>(`${API.users}/${id}/role`, { role });
  }

  /** ADMIN. */
  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${API.users}/${id}`);
  }
}
