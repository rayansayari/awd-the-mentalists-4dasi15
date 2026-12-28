import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { CatalogueApi } from '../../core/services/catalogue-api';
import { NameCrud, NameCrudConfig } from '../../shared/components/name-crud';

@Component({
  selector: 'app-category-admin',
  imports: [NameCrud],
  template: `<app-name-crud [config]="config" />`,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CategoryAdmin {
  private readonly api = inject(CatalogueApi);
  protected readonly config: NameCrudConfig = {
    title: 'Catégories',
    text: 'Elles rangent les services du catalogue.',
    icon: 'tag',
    addLabel: 'Ajouter une catégorie',
    editLabel: 'Modifier la catégorie',
    deleteMessage: 'La suppression est refusée tant que la catégorie contient des services.',
    list: () => this.api.categories(),
    create: (request) => this.api.createCategory(request),
    update: (id, request) => this.api.updateCategory(id, request),
    delete: (id) => this.api.deleteCategory(id),
  };
}
