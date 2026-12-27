import { environment } from '../../../environments/environment';

/** Toutes les requêtes passent par l'API Gateway : aucun port de microservice n'apparaît dans l'application. */
export const GATEWAY_URL = environment.gatewayUrl.replace(/\/+$/, '');

export const API = {
  auth: `${GATEWAY_URL}/api/v1/auth`,
  users: `${GATEWAY_URL}/api/v1/users`,
  services: `${GATEWAY_URL}/api/services`,
  categories: `${GATEWAY_URL}/api/categories`,
  providers: `${GATEWAY_URL}/api/providers`,
  skills: `${GATEWAY_URL}/api/skills`,
  bookings: `${GATEWAY_URL}/api/bookings`,
  payments: `${GATEWAY_URL}/api/payments`,
  reviews: `${GATEWAY_URL}/api/reviews`,
  notifications: `${GATEWAY_URL}/api/notifications`,
} as const;
