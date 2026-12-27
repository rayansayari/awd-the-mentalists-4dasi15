/** Contrats du user-service (`/api/v1/auth`, `/api/v1/users`). */
export type Role = 'CLIENT' | 'PROVIDER' | 'ADMIN';

export interface User {
  id: number;
  name: string;
  lastname: string;
  email: string;
  role: Role;
  imageUrl: string | null;
  createdAt: string;
  updatedAt: string | null;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: User;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  name: string;
  lastname: string;
  email: string;
  password: string;
  /** Le backend refuse ADMIN à l'inscription (403). */
  role: Exclude<Role, 'ADMIN'>;
}

export interface UpdateUserRequest {
  name?: string;
  lastname?: string;
  email?: string;
  imageUrl?: string;
}

export interface UpdatePasswordRequest {
  currentPassword: string;
  newPassword: string;
}

/** Claims écrits dans le jeton JWT Keycloak. */
export interface JwtClaims {
  sub?: string;
  id?: number;
  email?: string;
  role?: Role;
  realm_access?: { roles?: string[] };
  iat?: number;
  exp?: number;
}
