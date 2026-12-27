import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, of, throwError } from 'rxjs';
import {
  Availability,
  AvailabilityRequest,
  Provider,
  ProviderBookingInfo,
  ProviderPublicProfile,
  ProviderSkill,
  ProviderSkillRequest,
  ProviderUpdateRequest,
  Skill,
  SkillRequest,
  Zone,
  ZoneRequest,
} from '../models';
import { toApiError } from '../utils/api-error';
import { API } from './api-base';

@Injectable({ providedIn: 'root' })
export class ProviderApi {
  private readonly http = inject(HttpClient);

  // --- Fiches ---

  /** Prestataires actifs, sans donnée privée. Demande d'être connecté. */
  publicProviders(): Observable<ProviderPublicProfile[]> {
    return this.http.get<ProviderPublicProfile[]>(`${API.providers}/public`);
  }

  publicProfile(id: number): Observable<ProviderPublicProfile> {
    return this.http.get<ProviderPublicProfile>(`${API.providers}/${id}/public-profile`);
  }

  /** Compétences, zones et disponibilités utiles à la réservation. */
  bookingInfo(id: number): Observable<ProviderBookingInfo> {
    return this.http.get<ProviderBookingInfo>(`${API.providers}/${id}/booking-info`);
  }

  /** ADMIN. */
  list(): Observable<Provider[]> {
    return this.http.get<Provider[]>(API.providers);
  }

  /** ADMIN ou propriétaire. */
  get(id: number): Observable<Provider> {
    return this.http.get<Provider>(`${API.providers}/${id}`);
  }

  /** Fiche liée à un utilisateur, ou `null` s'il n'en a pas encore. */
  byUser(userId: number): Observable<Provider | null> {
    return this.http.get<Provider>(`${API.providers}/by-user/${userId}`).pipe(
      catchError((error: unknown) => (toApiError(error).status === 404 ? of(null) : throwError(() => error))),
    );
  }

  /** Crée la fiche, ou renvoie celle qui existe déjà. */
  createForUser(userId: number): Observable<Provider> {
    return this.http.post<Provider>(`${API.providers}/by-user/${userId}`, {});
  }

  update(id: number, request: ProviderUpdateRequest): Observable<Provider> {
    return this.http.put<Provider>(`${API.providers}/${id}`, request);
  }

  activate(id: number): Observable<Provider> {
    return this.http.patch<Provider>(`${API.providers}/${id}/activate`, {});
  }

  suspend(id: number): Observable<Provider> {
    return this.http.patch<Provider>(`${API.providers}/${id}/suspend`, {});
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${API.providers}/${id}`);
  }

  // --- Compétences d'un prestataire ---

  addSkill(providerId: number, request: ProviderSkillRequest): Observable<ProviderSkill> {
    return this.http.post<ProviderSkill>(`${API.providers}/${providerId}/skills`, request);
  }

  removeSkill(providerId: number, skillId: number): Observable<void> {
    return this.http.delete<void>(`${API.providers}/${providerId}/skills/${skillId}`);
  }

  // --- Zones ---

  addZone(providerId: number, request: ZoneRequest): Observable<Zone> {
    return this.http.post<Zone>(`${API.providers}/${providerId}/zones`, request);
  }

  updateZone(providerId: number, zoneId: number, request: ZoneRequest): Observable<Zone> {
    return this.http.put<Zone>(`${API.providers}/${providerId}/zones/${zoneId}`, request);
  }

  removeZone(providerId: number, zoneId: number): Observable<void> {
    return this.http.delete<void>(`${API.providers}/${providerId}/zones/${zoneId}`);
  }

  // --- Disponibilités ---

  addAvailability(providerId: number, request: AvailabilityRequest): Observable<Availability> {
    return this.http.post<Availability>(`${API.providers}/${providerId}/availabilities`, request);
  }

  updateAvailability(
    providerId: number,
    availabilityId: number,
    request: AvailabilityRequest,
  ): Observable<Availability> {
    return this.http.put<Availability>(
      `${API.providers}/${providerId}/availabilities/${availabilityId}`,
      request,
    );
  }

  removeAvailability(providerId: number, availabilityId: number): Observable<void> {
    return this.http.delete<void>(`${API.providers}/${providerId}/availabilities/${availabilityId}`);
  }

  // --- Référentiel des compétences ---

  skills(): Observable<Skill[]> {
    return this.http.get<Skill[]>(API.skills);
  }

  /** ADMIN ou PROVIDER. */
  createSkill(request: SkillRequest): Observable<Skill> {
    return this.http.post<Skill>(API.skills, request);
  }

  /** ADMIN. */
  updateSkill(id: number, request: SkillRequest): Observable<Skill> {
    return this.http.put<Skill>(`${API.skills}/${id}`, request);
  }

  /** ADMIN. */
  deleteSkill(id: number): Observable<void> {
    return this.http.delete<void>(`${API.skills}/${id}`);
  }
}
