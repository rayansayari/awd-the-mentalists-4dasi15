/** Contrats du booking-service (`/api/bookings`). */
export type BookingStatus = 'PENDING' | 'CONFIRMED' | 'CANCELLED' | 'COMPLETED';

export interface BookingHistoryEntry {
  id: number;
  bookingId: number;
  oldStatus: BookingStatus | null;
  newStatus: BookingStatus;
  changedAt: string;
}

export interface Booking {
  id: number;
  clientId: number;
  /** Identifiant de la fiche prestataire, pas de l'utilisateur. */
  providerId: number;
  serviceId: number;
  /** Nuls sur les réservations créées avant l'ajout de ces champs. */
  providerName: string | null;
  serviceName: string | null;
  bookingDate: string;
  startTime: string;
  endTime: string;
  totalPrice: number;
  status: BookingStatus;
  createdAt: string;
  history: BookingHistoryEntry[];
}

/** Le prix n'est pas envoyé : le backend le lit dans le catalogue. */
export interface BookingCreateRequest {
  clientId: number;
  providerId: number;
  serviceId: number;
  bookingDate: string;
  startTime: string;
  endTime: string;
}

export interface BookingUpdateRequest {
  serviceId?: number;
  bookingDate: string;
  startTime: string;
  endTime: string;
  status?: BookingStatus;
}
