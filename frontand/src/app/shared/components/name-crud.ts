import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable } from 'rxjs';
import { ConfirmService } from '../../core/services/confirm.service';
import { ToastService } from '../../core/services/toast.service';
import { ApiError, toApiError } from '../../core/utils/api-error';
import { applyServerErrors, notBlank, orNull } from '../../core/utils/forms';
import { loader } from '../../core/utils/loader';
import { FieldError } from './field-error';
import { Icon, IconName } from './icon';
import { Modal } from './modal';
import { PageHeader } from './page-header';
import { Pager, pageOf } from './pager';
import { EmptyState, ErrorState, Skeleton } from './states';

export interface NamedItem {
  id: number;
  name: string;
  description: string | null;
}
type NamedRequest = Omit<NamedItem, 'id'>;

export interface NameCrudConfig {
  title: string;
  text: string;
  icon: IconName;
  addLabel: string;
  editLabel: string;
  deleteMessage: string;
  list: () => Observable<NamedItem[]>;
  create: (request: NamedRequest) => Observable<NamedItem>;
  update: (id: number, request: NamedRequest) => Observable<NamedItem>;
  delete: (id: number) => Observable<void>;
}

/** Gestion d'une liste nom + description : catégories et compétences ont le même contrat. */
@Component({
  selector: 'app-name-crud',
  imports: [ReactiveFormsModule, PageHeader, Icon, Modal, FieldError, Pager, EmptyState, ErrorState, Skeleton],
  templateUrl: './name-crud.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class NameCrud implements OnInit {
  readonly config = input.required<NameCrudConfig>();
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);

  protected readonly items = loader(() => this.config().list(), { auto: false });
  protected readonly page = signal(0);
  private readonly sorted = computed(() =>
    [...(this.items.data() ?? [])].sort((a, b) => a.name.localeCompare(b.name, 'fr')),
  );
  protected readonly visible = computed(() => pageOf(this.sorted(), this.page()));

  /** `undefined` : formulaire fermé ; `null` : création. */
  protected readonly editing = signal<NamedItem | null | undefined>(undefined);
  protected readonly busy = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly form = inject(NonNullableFormBuilder).group({
    name: ['', [Validators.required, notBlank, Validators.maxLength(100)]],
    description: ['', Validators.maxLength(500)],
  });

  ngOnInit(): void {
    this.items.load();
  }

  protected edit(item: NamedItem | null): void {
    this.form.reset({ name: item?.name ?? '', description: item?.description ?? '' });
    this.error.set(null);
    this.editing.set(item);
  }

  protected save(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid || this.busy()) {
      return;
    }
    const { name, description } = this.form.getRawValue();
    const request = { name: name.trim(), description: orNull(description) };
    const item = this.editing();
    this.busy.set(true);
    this.error.set(null);
    (item ? this.config().update(item.id, request) : this.config().create(request)).subscribe({
      next: (saved) => {
        this.busy.set(false);
        this.editing.set(undefined);
        this.toast.success(item ? 'Modification enregistrée.' : `« ${saved.name} » ajouté.`);
        this.items.update((items) => [...items.filter((other) => other.id !== saved.id), saved]);
      },
      error: (error: unknown) => {
        const failure = toApiError(error);
        this.busy.set(false);
        this.error.set(failure);
        applyServerErrors(this.form, failure);
      },
    });
  }

  protected async remove(item: NamedItem): Promise<void> {
    const { confirmed } = await this.confirm.ask({
      title: `Supprimer « ${item.name} » ?`,
      message: this.config().deleteMessage,
      confirmLabel: 'Supprimer',
      danger: true,
    });
    if (confirmed) {
      this.config()
        .delete(item.id)
        .subscribe({
          next: () => {
            this.toast.success('Suppression enregistrée.');
            this.items.update((items) => items.filter((other) => other.id !== item.id));
          },
          error: (error: unknown) => this.toast.error(error),
        });
    }
  }
}
