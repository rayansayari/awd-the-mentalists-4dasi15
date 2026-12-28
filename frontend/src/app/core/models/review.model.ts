/** Contrats du review-service (`/api/reviews`). */
export type ReviewStatus = 'PUBLISHED' | 'HIDDEN' | 'DELETED';

export interface Review {
  id: number;
  bookingId: number;
  clientId: number;
  providerId: number;
  rating: number;
  comment: string | null;
  status: ReviewStatus;
  createdAt: string;
}

export interface ReviewCreateRequest {
  bookingId: number;
  providerId: number;
  rating: number;
  comment?: string | null;
}

export interface ReviewUpdateRequest {
  rating: number;
  comment?: string | null;
}

export interface RatingSummary {
  providerId: number;
  averageRating: number | null;
  ratingCount: number;
}

export interface ReviewEligibility {
  bookingId: number;
  eligible: boolean;
  reason: string;
}
