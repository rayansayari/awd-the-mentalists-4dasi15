import { JwtClaims } from '../models';

/** Lit les claims d'un jeton. La signature est vérifiée par le backend, jamais ici. */
export function decodeJwt(token: string): JwtClaims | null {
  try {
    const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const bytes = Uint8Array.from(atob(payload), (char) => char.charCodeAt(0));
    return JSON.parse(new TextDecoder().decode(bytes)) as JwtClaims;
  } catch {
    return null;
  }
}

/** Vrai si le jeton est illisible, expiré, ou expire dans moins de `marginSeconds`. */
export function isJwtExpired(token: string, marginSeconds = 0, nowMs = Date.now()): boolean {
  const exp = decodeJwt(token)?.exp;
  return exp === undefined || exp * 1000 <= nowMs + marginSeconds * 1000;
}
