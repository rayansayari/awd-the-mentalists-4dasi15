import { Directive, TemplateRef, ViewContainerRef, effect, inject, input } from '@angular/core';
import { Role } from '../../core/models';
import { AuthService } from '../../core/services/auth.service';

/** `*appHasRole="'ADMIN'"` : n'affiche le bloc que pour ce rôle. */
@Directive({ selector: '[appHasRole]' })
export class HasRole {
  readonly appHasRole = input.required<Role | Role[]>();

  constructor() {
    const template = inject(TemplateRef);
    const container = inject(ViewContainerRef);
    const auth = inject(AuthService);
    effect(() => {
      const role = auth.role();
      container.clear();
      if (role !== null && [this.appHasRole()].flat().includes(role)) {
        container.createEmbeddedView(template);
      }
    });
  }
}
