import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CatalogService,
  CatalogServiceRequest,
  Category,
  CategoryRequest,
  ServiceFilter,
  ServiceStatus,
} from '../models';
import { API } from './api-base';

/** Lecture publique, écriture réservée à l'ADMIN. */
@Injectable({ providedIn: 'root' })
export class CatalogueApi {
  private readonly http = inject(HttpClient);

  services(filter: ServiceFilter = {}): Observable<CatalogService[]> {
    let params = new HttpParams();
    if (filter.minPrice != null) {
      params = params.set('minPrice', filter.minPrice);
    }
    if (filter.maxPrice != null) {
      params = params.set('maxPrice', filter.maxPrice);
    }
    if (filter.includeUnavailable) {
      params = params.set('includeUnavailable', true);
    }
    return this.http.get<CatalogService[]>(API.services, { params });
  }

  service(id: number): Observable<CatalogService> {
    return this.http.get<CatalogService>(`${API.services}/${id}`);
  }

  servicesByCategory(categoryId: number): Observable<CatalogService[]> {
    return this.http.get<CatalogService[]>(`${API.services}/category/${categoryId}`);
  }

  searchServices(name: string): Observable<CatalogService[]> {
    return this.http.get<CatalogService[]>(`${API.services}/search`, { params: { name } });
  }

  createService(request: CatalogServiceRequest): Observable<CatalogService> {
    return this.http.post<CatalogService>(API.services, request);
  }

  updateService(id: number, request: CatalogServiceRequest): Observable<CatalogService> {
    return this.http.put<CatalogService>(`${API.services}/${id}`, request);
  }

  updateServiceStatus(id: number, status: ServiceStatus): Observable<CatalogService> {
    return this.http.patch<CatalogService>(`${API.services}/${id}/status`, { status });
  }

  deleteService(id: number): Observable<void> {
    return this.http.delete<void>(`${API.services}/${id}`);
  }

  categories(): Observable<Category[]> {
    return this.http.get<Category[]>(API.categories);
  }

  createCategory(request: CategoryRequest): Observable<Category> {
    return this.http.post<Category>(API.categories, request);
  }

  updateCategory(id: number, request: CategoryRequest): Observable<Category> {
    return this.http.put<Category>(`${API.categories}/${id}`, request);
  }

  deleteCategory(id: number): Observable<void> {
    return this.http.delete<void>(`${API.categories}/${id}`);
  }
}
