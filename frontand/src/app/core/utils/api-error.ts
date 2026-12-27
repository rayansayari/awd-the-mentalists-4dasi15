import { HttpErrorResponse } from '@angular/common/http';

/** Erreur unique pour toute l'application, quel que soit le microservice qui a répondu. */
export class ApiError extends Error {
  constructor(
    /** Code HTTP, 0 si la Gateway est injoignable. */
    readonly status: number,
    message: string,
    /** Erreurs de validation par champ, telles que le backend les nomme. */
    readonly fields: Record<string, string> = {},
  ) {
    super(message);
    this.name = 'ApiError';
  }

  get isNetwork(): boolean {
    return this.status === 0;
  }
}

const BY_STATUS: Record<number, string> = {
  0: "Impossible de joindre le serveur. Vérifiez que l'API Gateway est démarrée, puis réessayez.",
  400: 'La demande est incorrecte. Vérifiez les champs.',
  401: 'Votre session a expiré. Reconnectez-vous.',
  402: 'Le paiement a été refusé.',
  403: "Vous n'avez pas le droit de faire cette action.",
  404: "Cet élément n'existe pas ou plus.",
  409: "Cette action n'est plus possible : la donnée a changé entre-temps.",
  429: 'Trop de demandes en peu de temps. Patientez une minute, puis réessayez.',
  500: 'Le serveur a rencontré une erreur. Réessayez dans un instant.',
  502: 'Un service ne répond pas. Réessayez dans un instant.',
  503: 'Un service est momentanément indisponible. Réessayez dans un instant.',
  504: 'Un service met trop de temps à répondre. Réessayez dans un instant.',
};

/** Le user-service et le notification-service répondent en anglais. */
const TRANSLATIONS: Record<string, string> = {
  'Invalid email or password': 'E-mail ou mot de passe incorrect.',
  'Email is already registered': 'Un compte existe déjà avec cet e-mail.',
  'Email is already in use': 'Cet e-mail est déjà utilisé par un autre compte.',
  'Current password is incorrect': 'Le mot de passe actuel est incorrect.',
  'Resource conflict or duplicate value': 'Cette valeur est déjà utilisée.',
  'Email must be valid': "L'e-mail n'est pas valide.",
  'Password must be between 8 and 100 characters':
    'Le mot de passe doit contenir entre 8 et 100 caractères.',
  'New password must be between 8 and 100 characters':
    'Le mot de passe doit contenir entre 8 et 100 caractères.',
};

/** Messages techniques qui n'apprennent rien à l'utilisateur : on garde celui du code HTTP. */
const GENERIC =
  /^(validation failed|access denied|authentication required|valid jwt required|acc[eè]s refus[eé]|authentification|rate limit|internal server error|not found|no message available|erreur interne)/i;

export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) {
    return error;
  }
  if (!(error instanceof HttpErrorResponse)) {
    return new ApiError(-1, "Une erreur inattendue s'est produite.");
  }
  const body = readBody(error.error);
  const fields = readFields(body);
  const raw = typeof body?.['message'] === 'string' ? (body['message'] as string).trim() : '';
  const fallback = BY_STATUS[error.status] ?? "Une erreur inattendue s'est produite.";
  const message = raw && error.status < 500 && !GENERIC.test(raw) ? (TRANSLATIONS[raw] ?? raw) : fallback;
  return new ApiError(error.status, message, fields);
}

function readBody(body: unknown): Record<string, unknown> | null {
  if (typeof body === 'string') {
    try {
      return readBody(JSON.parse(body));
    } catch {
      return null;
    }
  }
  return body !== null && typeof body === 'object' ? (body as Record<string, unknown>) : null;
}

/** `validationErrors` partout, sauf `details` (payment) et `fieldErrors` (notification). */
function readFields(body: Record<string, unknown> | null): Record<string, string> {
  const source = body?.['validationErrors'] ?? body?.['details'] ?? body?.['fieldErrors'];
  if (source === null || typeof source !== 'object') {
    return {};
  }
  return Object.fromEntries(
    Object.entries(source as Record<string, unknown>).map(([field, message]) => {
      const text = String(message);
      return [field, TRANSLATIONS[text] ?? text];
    }),
  );
}
