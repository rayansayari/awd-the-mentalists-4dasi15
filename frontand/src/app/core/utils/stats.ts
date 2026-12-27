import { parseIsoDate } from './date';

export interface ChartPoint {
  label: string;
  value: number;
  /** Libellé complet pour l'infobulle et le tableau. */
  hint?: string;
}

const SHORT = new Intl.DateTimeFormat('fr-FR', { month: 'short' });
const LONG = new Intl.DateTimeFormat('fr-FR', { month: 'long', year: 'numeric' });

/** Regroupe par mois sur les `months` derniers mois (mois vides compris), jusqu'au mois de `until`. */
export function groupByMonth<T>(
  items: readonly T[],
  dateOf: (item: T) => string,
  valueOf: (item: T) => number = () => 1,
  months = 6,
  until: Date = new Date(),
): ChartPoint[] {
  const totals = new Map<string, number>();
  for (const item of items) {
    const key = dateOf(item).slice(0, 7);
    totals.set(key, (totals.get(key) ?? 0) + valueOf(item));
  }
  return Array.from({ length: months }, (_, index) => {
    const month = new Date(until.getFullYear(), until.getMonth() - (months - 1 - index), 1);
    const key = `${month.getFullYear()}-${String(month.getMonth() + 1).padStart(2, '0')}`;
    const first = parseIsoDate(`${key}-01`);
    return { label: SHORT.format(first), hint: LONG.format(first), value: totals.get(key) ?? 0 };
  });
}

/** Compte par libellé, du plus fréquent au moins fréquent. */
export function countBy<T>(items: readonly T[], labelOf: (item: T) => string, limit = 6): ChartPoint[] {
  const counts = new Map<string, number>();
  for (const item of items) {
    const label = labelOf(item);
    counts.set(label, (counts.get(label) ?? 0) + 1);
  }
  return [...counts]
    .map(([label, value]) => ({ label, value }))
    .sort((a, b) => b.value - a.value)
    .slice(0, limit);
}
