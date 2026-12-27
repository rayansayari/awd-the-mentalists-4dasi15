import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { ProviderApi } from '../../core/services/provider-api';
import { NameCrud, NameCrudConfig } from '../../shared/components/name-crud';

@Component({
  selector: 'app-skill-admin',
  imports: [NameCrud],
  template: `<app-name-crud [config]="config" />`,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SkillAdmin {
  private readonly api = inject(ProviderApi);
  protected readonly config: NameCrudConfig = {
    title: 'Compétences',
    text: "Une compétence relie un prestataire à un service : donnez-lui le nom exact d'un service ou d'une catégorie du catalogue.",
    icon: 'shield',
    addLabel: 'Ajouter une compétence',
    editLabel: 'Modifier la compétence',
    deleteMessage: 'La suppression est refusée tant que des prestataires ont cette compétence.',
    list: () => this.api.skills(),
    create: (request) => this.api.createSkill(request),
    update: (id, request) => this.api.updateSkill(id, request),
    delete: (id) => this.api.deleteSkill(id),
  };
}
