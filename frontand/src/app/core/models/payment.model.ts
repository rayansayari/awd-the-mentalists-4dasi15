/** Contrats du payment-service (`/api/payments`). */
export type PaymentStatus = 'PENDING' | 'SUCCEEDED' | 'FAILED' | 'REFUNDED';
export type PaymentMethod = 'CARD' | 'BANK_TRANSFER';

export interface Payment {
  id: number;
  bookingId: number;
  clientId: number;
  providerId: number;
  amount: number;
  currency: string;
  method: PaymentMethod;
  status: PaymentStatus;
  idempotencyKey: string;
  createdAt: string;
}

export interface PaymentCreateRequest {
  bookingId: number;
  clientId: number;
  providerId: number;
  amount: number;
  currency: string;
  method: PaymentMethod;
  idempotencyKey: string;
}

export interface PaymentUpdateRequest {
  amount: number;
  method: PaymentMethod;
}

export interface RefundRequest {
  /** Absent : remboursement total. */
  amount?: number;
  reason?: string;
}

export interface Refund {
  id: number;
  paymentId: number;
  amount: number;
  reason: string | null;
  createdAt: string;
}

export interface Invoice {
  id: number;
  number: string;
  issuedAt: string;
  paymentId: number;
  bookingId: number;
  clientId: number;
  amount: number;
  currency: string;
}
