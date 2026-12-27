/** Contrats du catalogue-service (`/api/services`, `/api/categories`). */
export interface Category {
  id: number;
  name: string;
  description: string | null;
  createdAt: string;
}

export interface CategoryRequest {
  name: string;
  description?: string | null;
}

/** Orthographe imposée par l'énumération Java `ServiceStatus`. */
export type ServiceStatus = 'Available' | 'Inavailable';

export interface CatalogService {
  id: number;
  name: string;
  description: string | null;
  price: number;
  /** Durée en minutes. */
  duration: number;
  categoryId: number;
  status: ServiceStatus;
  createdAt: string;
}

export interface CatalogServiceRequest {
  name: string;
  description?: string | null;
  price: number;
  duration: number;
  categoryId: number;
  status?: ServiceStatus;
}

export interface ServiceFilter {
  minPrice?: number | null;
  maxPrice?: number | null;
  includeUnavailable?: boolean;
}
