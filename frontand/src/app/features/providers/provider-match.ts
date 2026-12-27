import { ProviderPublicProfile } from '../../core/models';

/**
 * Un prestataire propose un service si l'une de ses compétences porte le nom du service ou de sa
 * catégorie : c'est la règle qu'applique le provider-service quand on ajoute une compétence.
 */
export function offers(
  provider: Pick<ProviderPublicProfile, 'skills'>,
  serviceName: string,
  categoryName: string,
): boolean {
  const names = [serviceName, categoryName].filter(Boolean).map((name) => name.toLowerCase());
  return provider.skills.some((skill) => names.includes(skill.toLowerCase()));
}
