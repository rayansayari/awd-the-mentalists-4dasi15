import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { forkJoin } from 'rxjs';
import { CatalogService, Category } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';
import { CatalogueApi } from '../../core/services/catalogue-api';
import { loader } from '../../core/utils/loader';
import { Icon } from '../../shared/components/icon';
import { PageHeader } from '../../shared/components/page-header';
import { Pager, pageOf } from '../../shared/components/pager';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { ServiceCard } from './service-card';

type Sort = 'nom' | 'prix' | 'prix-desc' | 'duree';

const SORTS: Record<Sort, (a: CatalogService, b: CatalogService) => number> = {
  nom: (a, b) => a.name.localeCompare(b.name, 'fr'),
  prix: (a, b) => a.price - b.price,
  'prix-desc': (a, b) => b.price - a.price,
  duree: (a, b) => a.duration - b.duration,
};
const PAGE = 12;

/** Catalogue public. Les filtres vivent dans l'adresse : une recherche se partage et survit au retour arrière. */
@Component({
  selector: 'app-service-list',
  imports: [PageHeader, ServiceCard, Icon, Skeleton, EmptyState, ErrorState, Pager],
  templateUrl: './service-list.html',
  styleUrl: './service-list.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ServiceList {
  readonly recherche = input<string>();
  readonly categorie = input<string>();
  readonly prixMax = input<string>();
  readonly tri = input<string>();

  private readonly api = inject(CatalogueApi);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  protected readonly base = inject(AuthService).role() === 'CLIENT' ? '/client/catalogue' : '/catalogue';

  protected readonly catalogue = loader(() =>
    forkJoin({ services: this.api.services(), categories: this.api.categories() }),
  );
  protected readonly page = signal(0);
  protected readonly pageSize = PAGE;
  protected readonly sort = computed<Sort>(() => {
    const value = this.tri() as Sort;
    return SORTS[value] ? value : 'nom';
  });

  protected readonly results = computed(() => {
    const words = normalize(this.recherche() ?? '').split(' ').filter(Boolean);
    const categoryId = Number(this.categorie()) || null;
    const maxPrice = this.prixMax() ? Number(this.prixMax()) : null;
    return (this.catalogue.data()?.services ?? [])
      .filter((service) => {
        const text = normalize(`${service.name} ${service.description ?? ''}`);
        return (
          words.every((word) => text.includes(word)) &&
          (categoryId === null || service.categoryId === categoryId) &&
          (maxPrice === null || Number.isNaN(maxPrice) || service.price <= maxPrice)
        );
      })
      .sort(SORTS[this.sort()]);
  });
  protected readonly visible = computed(() => pageOf(this.results(), this.page(), PAGE));
  protected readonly filtered = computed(() => !!(this.recherche() || this.categorie() || this.prixMax()));

  constructor() {
    effect(() => {
      this.results();
      this.page.set(0);
    });
  }

  protected set(params: Record<string, string | null>): void {
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: params,
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  protected reset(): void {
    this.set({ recherche: null, categorie: null, prixMax: null });
  }

  protected nameOf(categories: Category[], id: number): string {
    return categories.find((category) => category.id === id)?.name ?? '';
  }
}

/** Minuscules et sans accents : « Électricité » se trouve avec « electricite ». */
export function normalize(text: string): string {
  return text
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()
    .trim();
}
