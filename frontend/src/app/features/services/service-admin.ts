import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { CatalogService, ServiceStatus } from '../../core/models';
import { CatalogueApi } from '../../core/services/catalogue-api';
import { ConfirmService } from '../../core/services/confirm.service';
import { ToastService } from '../../core/services/toast.service';
import { ApiError, toApiError } from '../../core/utils/api-error';
import { applyServerErrors, notBlank, orNull } from '../../core/utils/forms';
import { loader } from '../../core/utils/loader';
import { FieldError } from '../../shared/components/field-error';
import { Icon } from '../../shared/components/icon';
import { Modal } from '../../shared/components/modal';
import { PageHeader } from '../../shared/components/page-header';
import { Pager, pageOf } from '../../shared/components/pager';
import { EmptyState, ErrorState, Skeleton } from '../../shared/components/states';
import { StatusBadge } from '../../shared/components/status-badge';
import { DurationPipe, MoneyPipe } from '../../shared/pipes/format.pipes';
import { normalize } from './service-list';

@Component({
  selector: 'app-service-admin',
  imports: [ReactiveFormsModule, RouterLink, PageHeader, Icon, Modal, FieldError, Pager, EmptyState, ErrorState, Skeleton, StatusBadge, MoneyPipe, DurationPipe],
  templateUrl: './service-admin.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ServiceAdmin {
  private readonly api = inject(CatalogueApi);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);

  protected readonly data = loader(() =>
    forkJoin({
      services: this.api.services({ includeUnavailable: true }),
      categories: this.api.categories(),
    }),
  );
  protected readonly query = signal('');
  protected readonly category = signal<number | null>(null);
  protected readonly page = signal(0);
  protected readonly categoryNames = computed(
    () => new Map(this.data.data()?.categories.map((category) => [category.id, category.name])),
  );
  protected readonly results = computed(() => {
    const text = normalize(this.query());
    return (this.data.data()?.services ?? [])
      .filter(
        (service) =>
          (this.category() === null || service.categoryId === this.category()) &&
          (!text || normalize(`${service.name} ${service.description ?? ''}`).includes(text)),
      )
      .sort((a, b) => b.id - a.id);
  });
  protected readonly visible = computed(() => pageOf(this.results(), this.page()));

  /** `undefined` : formulaire fermé ; `null` : création. */
  protected readonly editing = signal<CatalogService | null | undefined>(undefined);
  protected readonly busy = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly form = inject(NonNullableFormBuilder).group({
    name: ['', [Validators.required, notBlank, Validators.maxLength(150)]],
    description: ['', Validators.maxLength(1000)],
    price: [0, [Validators.required, Validators.min(0)]],
    duration: [60, [Validators.required, Validators.min(1), Validators.pattern(/^\d+$/)]],
    categoryId: ['', Validators.required],
    status: 'Available' as ServiceStatus,
  });

  protected search(value: string): void {
    this.query.set(value);
    this.page.set(0);
  }

  protected filter(value: string): void {
    this.category.set(value ? Number(value) : null);
    this.page.set(0);
  }

  protected edit(service: CatalogService | null): void {
    this.form.reset(
      service
        ? {
            name: service.name,
            description: service.description ?? '',
            price: service.price,
            duration: service.duration,
            categoryId: String(service.categoryId),
            status: service.status,
          }
        : undefined,
    );
    this.error.set(null);
    this.editing.set(service);
  }

  protected save(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) {
      return;
    }
    const value = this.form.getRawValue();
    const request = {
      ...value,
      name: value.name.trim(),
      description: orNull(value.description),
      categoryId: Number(value.categoryId),
    };
    const service = this.editing();
    this.busy.set(true);
    this.error.set(null);
    (service ? this.api.updateService(service.id, request) : this.api.createService(request)).subscribe({
      next: (saved) => {
        this.busy.set(false);
        this.editing.set(undefined);
        this.toast.success(service ? 'Service mis à jour.' : 'Service ajouté au catalogue.');
        this.replace(saved);
      },
      error: (error: unknown) => {
        const failure = toApiError(error);
        this.busy.set(false);
        this.error.set(failure);
        applyServerErrors(this.form, failure);
      },
    });
  }

  protected toggle(service: CatalogService): void {
    const status: ServiceStatus = service.status === 'Available' ? 'Inavailable' : 'Available';
    this.api.updateServiceStatus(service.id, status).subscribe({
      next: (saved) => {
        this.toast.success(status === 'Available' ? 'Service rendu disponible.' : 'Service retiré du catalogue public.');
        this.replace(saved);
      },
      error: (error: unknown) => this.toast.error(error),
    });
  }

  protected async remove(service: CatalogService): Promise<void> {
    const { confirmed } = await this.confirm.ask({
      title: `Supprimer « ${service.name} » ?`,
      message: 'Il ne pourra plus être réservé. Pour une pause, rendez-le plutôt indisponible.',
      confirmLabel: 'Supprimer le service',
      danger: true,
    });
    if (confirmed) {
      this.api.deleteService(service.id).subscribe({
        next: () => {
          this.toast.success('Service supprimé.');
          this.data.update((data) => ({
            ...data,
            services: data.services.filter((item) => item.id !== service.id),
          }));
        },
        error: (error: unknown) => this.toast.error(error),
      });
    }
  }

  private replace(saved: CatalogService): void {
    this.data.update((data) => ({
      ...data,
      services: [saved, ...data.services.filter((item) => item.id !== saved.id)],
    }));
  }
}
