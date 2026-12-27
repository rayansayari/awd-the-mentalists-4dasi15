import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { CatalogueApi } from '../../core/services/catalogue-api';
import { loader } from '../../core/utils/loader';
import { Door } from '../../shared/components/door';
import { Icon, IconName } from '../../shared/components/icon';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { Reveal } from '../../shared/directives/reveal.directive';
import { DurationPipe, MoneyPipe } from '../../shared/pipes/format.pipes';
import { ServiceCard } from '../services/service-card';

@Component({
  selector: 'app-home',
  imports: [RouterLink, Door, Icon, ServiceCard, Skeleton, ErrorState, EmptyState, Reveal, MoneyPipe, DurationPipe],
  templateUrl: './home.html',
  styleUrl: './home.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class Home {
  private readonly api = inject(CatalogueApi);
  private readonly router = inject(Router);
  protected readonly auth = inject(AuthService);
  protected readonly query = signal('');

  protected readonly catalogue = loader(() =>
    forkJoin({ services: this.api.services(), categories: this.api.categories() }),
  );
  /** Derniers services ajoutés au catalogue. */
  protected readonly recent = computed(() =>
    [...(this.catalogue.data()?.services ?? [])].sort((a, b) => b.id - a.id).slice(0, 6),
  );
  protected readonly behindDoor = computed(() => this.recent().slice(0, 3));

  protected readonly steps: { icon: IconName; title: string; text: string }[] = [
    {
      icon: 'wrench',
      title: 'Choisissez un service',
      text: 'Le prix et la durée sont affichés avant de réserver.',
    },
    {
      icon: 'calendar-days',
      title: 'Réservez un créneau',
      text: 'Vous voyez les jours et les heures de chaque prestataire.',
    },
    {
      icon: 'credit-card',
      title: 'Payez en ligne',
      text: 'La réservation est confirmée dès que le paiement est accepté.',
    },
    {
      icon: 'star',
      title: 'Donnez votre avis',
      text: 'Une fois le service terminé, votre note aide les autres clients.',
    },
  ];

  protected categoryName(id: number): string {
    return this.catalogue.data()?.categories.find((category) => category.id === id)?.name ?? '';
  }

  protected search(event: Event): void {
    event.preventDefault();
    const recherche = this.query().trim();
    void this.router.navigate(['/catalogue'], { queryParams: recherche ? { recherche } : {} });
  }
}
