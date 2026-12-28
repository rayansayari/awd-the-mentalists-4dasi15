import { Injectable, inject } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Provider } from '../../core/models';
import { ConfirmService } from '../../core/services/confirm.service';
import { ProviderApi } from '../../core/services/provider-api';
import { ToastService } from '../../core/services/toast.service';

/** Mise en ligne, suspension et suppression d'une fiche. `null` si rien n'a changé. */
@Injectable({ providedIn: 'root' })
export class ProviderStatusActions {
  private readonly api = inject(ProviderApi);
  private readonly confirm = inject(ConfirmService);
  private readonly toast = inject(ToastService);

  activate(provider: Provider): Promise<Provider | null> {
    return this.run(this.api.activate(provider.id), 'Fiche active : les clients peuvent réserver.');
  }

  async suspend(provider: Provider): Promise<Provider | null> {
    const { confirmed } = await this.confirm.ask({
      title: 'Suspendre cette fiche ?',
      message: 'Elle disparaît de la liste des prestataires et ne peut plus être réservée. Les réservations déjà prises restent valables.',
      confirmLabel: 'Suspendre la fiche',
      danger: true,
    });
    return confirmed ? this.run(this.api.suspend(provider.id), 'Fiche suspendue.') : null;
  }

  async delete(provider: Provider): Promise<boolean> {
    const { confirmed } = await this.confirm.ask({
      title: 'Supprimer cette fiche ?',
      message: 'Compétences, zones et horaires seront supprimés définitivement. Pour une pause, suspendez plutôt la fiche.',
      confirmLabel: 'Supprimer la fiche',
      danger: true,
    });
    if (!confirmed) {
      return false;
    }
    try {
      await firstValueFrom(this.api.delete(provider.id), { defaultValue: undefined });
      this.toast.success('Fiche supprimée.');
      return true;
    } catch (error) {
      this.toast.error(error);
      return false;
    }
  }

  private async run(request: Observable<Provider>, message: string): Promise<Provider | null> {
    try {
      const provider = await firstValueFrom(request);
      this.toast.success(message);
      return provider;
    } catch (error) {
      this.toast.error(error);
      return null;
    }
  }
}
