import { AuthResponse, Booking, Payment, Role, User } from '../core/models';

/** Jeton de test non signé : le frontend lit les claims, seul le backend vérifie la signature. */
export function fakeJwt(claims: { id: number; role: Role; email?: string; exp?: number }): string {
  const encode = (value: object) =>
    btoa(String.fromCharCode(...new TextEncoder().encode(JSON.stringify(value))))
      .replace(/\+/g, '-')
      .replace(/\//g, '_')
      .replace(/=+$/, '');
  const now = Math.floor(Date.now() / 1000);
  return `${encode({ alg: 'HS256' })}.${encode({ iat: now, exp: now + 900, ...claims })}.signature`;
}

export function fakeUser(id: number, role: Role): User {
  return {
    id,
    name: 'Amira',
    lastname: 'Ben Salah',
    email: 'amira@example.com',
    role,
    imageUrl: null,
    createdAt: '2026-12-01T10:00:00Z',
    updatedAt: '2026-12-01T10:00:00Z',
  };
}

export function fakeAuth(role: Role = 'CLIENT', options: { exp?: number; refreshToken?: string } = {}): AuthResponse {
  return {
    accessToken: fakeJwt({ id: 7, role, ...(options.exp ? { exp: options.exp } : {}) }),
    refreshToken: options.refreshToken ?? 'refresh-1',
    tokenType: 'Bearer',
    expiresIn: 900,
    user: fakeUser(7, role),
  };
}

export function fakeBooking(changes: Partial<Booking> = {}): Booking {
  return {
    id: 1,
    clientId: 7,
    providerId: 3,
    serviceId: 5,
    bookingDate: '2026-12-30',
    startTime: '09:00:00',
    endTime: '10:00:00',
    status: 'PENDING',
    totalPrice: 80,
    serviceName: 'Plomberie',
    providerName: 'Sami Trabelsi',
    ...changes,
  } as Booking;
}

export function fakePayment(changes: Partial<Payment> = {}): Payment {
  return { id: 9, bookingId: 1, clientId: 7, providerId: 3, amount: 80, currency: 'TND', status: 'SUCCEEDED', ...changes } as Payment;
}
