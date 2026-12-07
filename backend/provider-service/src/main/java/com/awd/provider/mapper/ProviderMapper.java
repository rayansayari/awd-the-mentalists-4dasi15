package com.awd.provider.mapper;

import com.awd.provider.client.UserInfo;
import com.awd.provider.dto.ProviderResponse;
import com.awd.provider.dto.ProviderUpdateRequest;
import com.awd.provider.entity.Provider;
import org.springframework.stereotype.Component;

/** Convertit Entity <-> DTO (evite d'exposer les entites et les boucles JSON). */
@Component
public class ProviderMapper {

    /** Copie les champs modifiables du DTO dans une entite existante (utilise pour PUT). */
    public void apply(Provider p, ProviderUpdateRequest r) {
        p.setDescription(r.description());
        p.setExperienceYears(r.experienceYears());
    }

    /** @param user identite issue du User Service ; peut etre null (service indisponible). */
    public ProviderResponse toResponse(Provider p, UserInfo user) {
        return new ProviderResponse(p.getId(), p.getUserId(),
                user == null ? null : user.name(),
                user == null ? null : user.lastname(),
                user == null ? null : user.email(),
                user == null ? null : user.imageUrl(),
                p.getDescription(), p.getExperienceYears(),
                p.getStatus(), p.getCreatedAt(), p.getUpdatedAt());
    }
}
