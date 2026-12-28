import { ChangeDetectionStrategy, Component, computed, input, signal } from '@angular/core';
import { ChartPoint } from '../../core/utils/stats';
import { Icon } from './icon';

/**
 * Graphique à une seule série : colonnes pour une suite de mois, barres horizontales pour des catégories.
 * Une seule couleur (la longueur porte la valeur), infobulle au survol et au clavier, et vue en tableau.
 */
@Component({
  selector: 'app-chart',
  imports: [Icon],
  templateUrl: './chart.html',
  styleUrl: './chart.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Chart {
  readonly title = input.required<string>();
  readonly points = input.required<ChartPoint[]>();
  readonly kind = input<'columns' | 'bars'>('columns');
  /** Nom de la grandeur, pour l'en-tête du tableau. */
  readonly unit = input('Nombre');
  readonly format = input<(value: number) => string>((value) => value.toLocaleString('fr-FR'));
  readonly emptyText = input('Rien à afficher pour le moment.');

  protected readonly asTable = signal(false);
  protected readonly active = signal<number | null>(null);
  protected readonly isEmpty = computed(() => this.points().every((point) => point.value === 0));
  protected readonly ceiling = computed(() => niceCeiling(Math.max(...this.points().map((point) => point.value), 0)));
  protected readonly ticks = computed(() => [this.ceiling(), this.ceiling() / 2, 0]);

  protected percent(value: number): number {
    return this.ceiling() ? (value / this.ceiling()) * 100 : 0;
  }
}

/** Arrondit au-dessus à une valeur paire et lisible, pour que la moitié de l'axe reste un nombre simple. */
export function niceCeiling(max: number): number {
  if (max <= 2) {
    return 2;
  }
  const power = 10 ** Math.floor(Math.log10(max));
  for (const factor of [1, 2, 4, 6, 8, 10]) {
    if (max <= factor * power && Number.isInteger((factor * power) / 2)) {
      return factor * power;
    }
  }
  return 10 * power;
}
