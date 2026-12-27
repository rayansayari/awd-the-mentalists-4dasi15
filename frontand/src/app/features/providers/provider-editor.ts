import { ChangeDetectionStrategy, Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable, of, switchMap } from 'rxjs';
import { Availability, DayOfWeek, Provider, ProviderBookingInfo, Zone } from '../../core/models';
import { CatalogueApi } from '../../core/services/catalogue-api';
import { ConfirmService } from '../../core/services/confirm.service';
import { ProviderApi } from '../../core/services/provider-api';
import { ToastService } from '../../core/services/toast.service';
import { ApiError, toApiError } from '../../core/utils/api-error';
import { applyServerErrors, notBlank, orNull, startBeforeEnd } from '../../core/utils/forms';
import { loader } from '../../core/utils/loader';
import { FieldError } from '../../shared/components/field-error';
import { Icon } from '../../shared/components/icon';
import { Modal } from '../../shared/components/modal';
import { ErrorState, Skeleton } from '../../shared/components/states';
import { DAYS, EXPERIENCE_LEVELS, experienceLabel } from '../../shared/labels';
import { HourPipe } from '../../shared/pipes/format.pipes';

/** Édition d'une fiche professionnelle, par son propriétaire ou par l'ADMIN. */
@Component({
  selector: 'app-provider-editor',
  imports: [ReactiveFormsModule, Icon, Modal, FieldError, ErrorState, Skeleton, HourPipe],
  templateUrl: './provider-editor.html',
  styleUrl: './provider-editor.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProviderEditor {
  readonly provider = input.required<Provider>();
  readonly changed = output<Provider>();
  /** Nombre d'éléments présents, pour guider la mise en ligne. */
  readonly completeness = output<{ skills: number; zones: number; availabilities: number }>();

  private readonly api = inject(ProviderApi);
  private readonly catalogue = inject(CatalogueApi);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);
  private readonly fb = inject(NonNullableFormBuilder);

  protected readonly days = DAYS;
  protected readonly levels = EXPERIENCE_LEVELS;
  protected readonly experienceLabel = experienceLabel;

  private readonly providerId = computed(() => this.provider().id);
  protected readonly info = loader(() => this.api.bookingInfo(this.providerId()), { auto: false });
  /** Compétences possibles : les services disponibles du catalogue. */
  protected readonly services = loader(() => this.catalogue.services());

  protected readonly availableServices = computed(() => {
    const owned = new Set(this.info.data()?.skills.map((skill) => skill.skillName.toLowerCase()));
    return (this.services.data() ?? [])
      .filter((service) => !owned.has(service.name.toLowerCase()))
      .sort((a, b) => a.name.localeCompare(b.name, 'fr'));
  });
  protected readonly week = computed(() =>
    DAYS.map((day) => ({
      ...day,
      slots: (this.info.data()?.availabilities ?? [])
        .filter((slot) => slot.dayOfWeek === day.value)
        .sort((a, b) => a.startTime.localeCompare(b.startTime)),
    })),
  );

  protected readonly busy = signal(false);
  protected readonly error = signal<ApiError | null>(null);
  protected readonly dialog = signal<'skill' | 'zone' | 'slot' | null>(null);
  protected readonly editingZone = signal<Zone | null>(null);
  protected readonly editingSlot = signal<Availability | null>(null);

  protected readonly about = this.fb.group({
    description: ['', Validators.maxLength(1000)],
    experienceYears: this.fb.control<number | null>(null, [Validators.min(0), Validators.pattern(/^\d+$/)]),
  });
  protected readonly skillForm = this.fb.group({
    service: ['', Validators.required],
    experienceLevel: 'INTERMEDIATE',
  });
  protected readonly zoneForm = this.fb.group({
    city: ['', [Validators.required, notBlank, Validators.maxLength(100)]],
    region: ['', Validators.maxLength(100)],
    postalCode: ['', Validators.maxLength(10)],
  });
  protected readonly slotForm = this.fb.group(
    {
      dayOfWeek: 'MONDAY' as DayOfWeek,
      startTime: ['08:00', Validators.required],
      endTime: ['17:00', Validators.required],
      isAvailable: true,
    },
    { validators: startBeforeEnd },
  );

  constructor() {
    effect(() => {
      this.providerId();
      untracked(() => {
        const { description, experienceYears } = this.provider();
        this.about.reset({ description: description ?? '', experienceYears });
        this.info.reset();
      });
    });
    effect(() => {
      const info = this.info.data();
      if (info) {
        this.completeness.emit({
          skills: info.skills.length,
          zones: info.zones.length,
          availabilities: info.availabilities.length,
        });
      }
    });
  }

  protected saveAbout(): void {
    this.about.markAllAsTouched();
    if (this.about.invalid || this.busy()) {
      return;
    }
    const { description, experienceYears } = this.about.getRawValue();
    this.busy.set(true);
    this.api.update(this.providerId(), { description: description.trim(), experienceYears }).subscribe({
      next: (provider) => {
        this.busy.set(false);
        this.about.markAsPristine();
        this.toast.success('Présentation enregistrée.');
        this.changed.emit(provider);
      },
      error: (error: unknown) => {
        const failure = toApiError(error);
        this.busy.set(false);
        applyServerErrors(this.about, failure);
        this.toast.error(failure);
      },
    });
  }

  // --- Compétences ---

  protected openSkill(): void {
    this.skillForm.reset();
    this.open('skill');
  }

  /**
   * Le provider-service relie une compétence au catalogue par son nom. Si aucune compétence ne
   * porte encore le nom du service, on la crée avant de l'ajouter à la fiche.
   */
  protected addSkill(): void {
    this.skillForm.markAllAsTouched();
    if (this.skillForm.invalid) {
      return;
    }
    const { service, experienceLevel } = this.skillForm.getRawValue();
    this.submit(
      this.api.skills().pipe(
        switchMap((skills) => {
          const existing = skills.find((skill) => skill.name.toLowerCase() === service.toLowerCase());
          return existing ? of(existing) : this.api.createSkill({ name: service });
        }),
        switchMap((skill) => this.api.addSkill(this.providerId(), { skillId: skill.id, experienceLevel })),
      ),
      'Compétence ajoutée.',
      (info, skill) => ({ ...info, skills: [...info.skills, skill] }),
    );
  }

  protected async removeSkill(skillId: number, name: string): Promise<void> {
    if (await this.sure(`Retirer « ${name} » ?`, 'Les clients ne pourront plus vous trouver pour ce service.', 'Retirer')) {
      this.run(this.api.removeSkill(this.providerId(), skillId), 'Compétence retirée.', (info) => ({
        ...info,
        skills: info.skills.filter((skill) => skill.skillId !== skillId),
      }));
    }
  }

  // --- Zones ---

  protected openZone(zone: Zone | null): void {
    this.editingZone.set(zone);
    this.zoneForm.reset({ city: zone?.city ?? '', region: zone?.region ?? '', postalCode: zone?.postalCode ?? '' });
    this.open('zone');
  }

  protected saveZone(): void {
    this.zoneForm.markAllAsTouched();
    if (this.zoneForm.invalid) {
      return;
    }
    const { city, region, postalCode } = this.zoneForm.getRawValue();
    const request = { city: city.trim(), region: orNull(region), postalCode: orNull(postalCode) };
    const zone = this.editingZone();
    this.submit(
      zone ? this.api.updateZone(this.providerId(), zone.id, request) : this.api.addZone(this.providerId(), request),
      zone ? 'Zone modifiée.' : 'Zone ajoutée.',
      (info, saved) => ({ ...info, zones: upsert(info.zones, saved) }),
      this.zoneForm,
    );
  }

  protected async removeZone(zone: Zone): Promise<void> {
    if (await this.sure(`Retirer ${zone.city} ?`, "Cette ville n'apparaîtra plus sur la fiche.", 'Retirer la zone')) {
      this.run(this.api.removeZone(this.providerId(), zone.id), 'Zone retirée.', (info) => ({
        ...info,
        zones: info.zones.filter((item) => item.id !== zone.id),
      }));
    }
  }

  // --- Disponibilités ---

  protected openSlot(slot: Availability | null, day: DayOfWeek = 'MONDAY'): void {
    this.editingSlot.set(slot);
    this.slotForm.reset(
      slot
        ? {
            dayOfWeek: slot.dayOfWeek,
            startTime: slot.startTime.slice(0, 5),
            endTime: slot.endTime.slice(0, 5),
            isAvailable: slot.isAvailable,
          }
        : { dayOfWeek: day },
    );
    this.open('slot');
  }

  protected saveSlot(): void {
    this.slotForm.markAllAsTouched();
    if (this.slotForm.invalid) {
      return;
    }
    const request = this.slotForm.getRawValue();
    const slot = this.editingSlot();
    this.submit(
      slot
        ? this.api.updateAvailability(this.providerId(), slot.id, request)
        : this.api.addAvailability(this.providerId(), request),
      slot ? 'Horaire modifié.' : 'Horaire ajouté.',
      (info, saved) => ({ ...info, availabilities: upsert(info.availabilities, saved) }),
      this.slotForm,
    );
  }

  protected async removeSlot(slot: Availability): Promise<void> {
    if (
      await this.sure(
        'Supprimer cet horaire ?',
        'Les réservations déjà prises ne changent pas. Sans aucun horaire, les clients peuvent proposer toutes les heures.',
        "Supprimer l'horaire",
      )
    ) {
      this.run(this.api.removeAvailability(this.providerId(), slot.id), 'Horaire supprimé.', (info) => ({
        ...info,
        availabilities: info.availabilities.filter((item) => item.id !== slot.id),
      }));
    }
  }

  // --- Outils ---

  protected close(): void {
    this.dialog.set(null);
  }

  private open(dialog: 'skill' | 'zone' | 'slot'): void {
    this.error.set(null);
    this.dialog.set(dialog);
  }

  private async sure(title: string, message: string, confirmLabel: string): Promise<boolean> {
    return (await this.confirm.ask({ title, message, confirmLabel, danger: true })).confirmed;
  }

  /** Envoi depuis une modale : l'erreur s'affiche dedans. */
  private submit<T>(
    request: Observable<T>,
    message: string,
    apply: (info: ProviderBookingInfo, result: T) => ProviderBookingInfo,
    form?: Parameters<typeof applyServerErrors>[0],
  ): void {
    if (this.busy()) {
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (result) => {
        this.busy.set(false);
        this.close();
        this.toast.success(message);
        this.info.update((info) => apply(info, result));
      },
      error: (error: unknown) => {
        const failure = toApiError(error);
        this.busy.set(false);
        this.error.set(failure);
        if (form) {
          applyServerErrors(form, failure);
        }
      },
    });
  }

  /** Action directe : l'erreur s'affiche dans un message. */
  private run(
    request: Observable<void>,
    message: string,
    apply: (info: ProviderBookingInfo) => ProviderBookingInfo,
  ): void {
    request.subscribe({
      next: () => {
        this.toast.success(message);
        this.info.update(apply);
      },
      error: (error: unknown) => this.toast.error(error),
    });
  }
}

const upsert = <T extends { id: number }>(items: T[], saved: T): T[] =>
  items.some((item) => item.id === saved.id)
    ? items.map((item) => (item.id === saved.id ? saved : item))
    : [...items, saved];
