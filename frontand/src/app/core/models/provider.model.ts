/** Contrats du provider-service (`/api/providers`, `/api/skills`). */
export type ProviderStatus = 'PENDING' | 'ACTIVE' | 'SUSPENDED' | 'INACTIVE';

export type DayOfWeek =
  | 'MONDAY'
  | 'TUESDAY'
  | 'WEDNESDAY'
  | 'THURSDAY'
  | 'FRIDAY'
  | 'SATURDAY'
  | 'SUNDAY';

/** Fiche complète : réservée au propriétaire et à l'ADMIN. */
export interface Provider {
  id: number;
  userId: number;
  firstName: string | null;
  lastName: string | null;
  email: string | null;
  imageUrl: string | null;
  description: string | null;
  experienceYears: number | null;
  status: ProviderStatus;
  createdAt: string;
  updatedAt: string | null;
}

/** Fiche publique : aucune donnée privée. */
export interface ProviderPublicProfile {
  id: number;
  userId: number;
  professionalName: string;
  description: string | null;
  experienceYears: number | null;
  status: ProviderStatus;
  skills: string[];
  serviceZones: string[];
}

export interface ProviderUpdateRequest {
  description?: string | null;
  experienceYears?: number | null;
}

export interface Skill {
  id: number;
  name: string;
  description: string | null;
}

export interface SkillRequest {
  name: string;
  description?: string | null;
}

export interface ProviderSkill {
  id: number;
  providerId: number;
  skillId: number;
  skillName: string;
  experienceLevel: string;
}

export interface ProviderSkillRequest {
  skillId: number;
  experienceLevel: string;
}

export interface Zone {
  id: number;
  providerId: number;
  city: string;
  region: string | null;
  postalCode: string | null;
}

export interface ZoneRequest {
  city: string;
  region?: string | null;
  postalCode?: string | null;
}

export interface Availability {
  id: number;
  providerId: number;
  dayOfWeek: DayOfWeek;
  startTime: string;
  endTime: string;
  isAvailable: boolean;
}

export interface AvailabilityRequest {
  dayOfWeek: DayOfWeek;
  startTime: string;
  endTime: string;
  isAvailable: boolean;
}

export interface ProviderBookingInfo {
  id: number;
  userId: number;
  status: ProviderStatus;
  active: boolean;
  skills: ProviderSkill[];
  zones: Zone[];
  availabilities: Availability[];
}
