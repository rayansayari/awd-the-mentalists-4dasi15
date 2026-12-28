import { ChangeDetectionStrategy, Component, computed, effect, inject, signal } from '@angular/core';
import { ProviderApi } from '../../core/services/provider-api';
import { loader } from '../../core/utils/loader';
import { Icon } from '../../shared/components/icon';
import { PageHeader } from '../../shared/components/page-header';
import { Pager, pageOf } from '../../shared/components/pager';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { normalize } from '../services/service-list';
import { ProviderCard } from './provider-card';

const PAGE = 9;
const distinct = (values: string[]) => [...new Set(values)].sort((a, b) => a.localeCompare(b, 'fr'));

@Component({
  selector: 'app-provider-list',
  imports: [PageHeader, Icon, ProviderCard, Skeleton, EmptyState, ErrorState, Pager],
  template: `
    <app-page-header title="Prestataires" text="Seuls les prestataires actifs apparaissent ici." />
    @if (providers.error(); as error) {
      <app-error [error]="error" (retry)="providers.load()" />
    } @else if (providers.data(); as list) {
      <div class="toolbar">
        <label class="search">
          <span class="sr-only">Rechercher un prestataire</span>
          <app-icon name="search" />
          <input type="search" placeholder="Nom ou présentation" [value]="query()" (input)="query.set($any($event.target).value)" />
        </label>
        <label>
          <span class="sr-only">Compétence</span>
          <select (change)="skill.set($any($event.target).value)">
            <option value="">Toutes les compétences</option>
            @for (name of skills(); track name) {
              <option [value]="name">{{ name }}</option>
            }
          </select>
        </label>
        <label>
          <span class="sr-only">Zone</span>
          <select (change)="zone.set($any($event.target).value)">
            <option value="">Toutes les zones</option>
            @for (name of zones(); track name) {
              <option [value]="name">{{ name }}</option>
            }
          </select>
        </label>
      </div>
      @if (visible().length) {
        <div class="grid-cards">
          @for (provider of visible(); track provider.id) {
            <app-provider-card [provider]="provider" />
          }
        </div>
        <app-pager [total]="results().length" [size]="size" [(page)]="page" />
      } @else {
        <app-empty
          icon="users"
          [title]="list.length ? 'Aucun prestataire ne correspond' : 'Aucun prestataire actif'"
          [text]="list.length ? 'Changez la compétence ou la zone.' : 'Revenez plus tard : les fiches apparaissent dès leur activation.'"
        />
      }
    } @else {
      <app-skeleton kind="cards" [count]="6" />
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProviderList {
  private readonly api = inject(ProviderApi);
  protected readonly providers = loader(() => this.api.publicProviders());
  protected readonly query = signal('');
  protected readonly skill = signal('');
  protected readonly zone = signal('');
  protected readonly page = signal(0);
  protected readonly size = PAGE;

  protected readonly skills = computed(() => distinct((this.providers.data() ?? []).flatMap((p) => p.skills)));
  protected readonly zones = computed(() => distinct((this.providers.data() ?? []).flatMap((p) => p.serviceZones)));
  protected readonly results = computed(() => {
    const text = normalize(this.query());
    return (this.providers.data() ?? []).filter(
      (provider) =>
        (!text || normalize(`${provider.professionalName} ${provider.description ?? ''}`).includes(text)) &&
        (!this.skill() || provider.skills.includes(this.skill())) &&
        (!this.zone() || provider.serviceZones.includes(this.zone())),
    );
  });
  protected readonly visible = computed(() => pageOf(this.results(), this.page(), PAGE));

  constructor() {
    effect(() => {
      this.results();
      this.page.set(0);
    });
  }
}
