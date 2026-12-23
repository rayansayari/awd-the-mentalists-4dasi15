package com.awd.provider.security;

import com.awd.provider.repository.ProviderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Verifications d'appartenance (ownership) utilisees dans @PreAuthorize :
 * compare l'identite authentifiee extraite du JWT avec la ressource ciblee.
 */
@Component("providerSecurity")
@RequiredArgsConstructor
public class ProviderSecurity {

    private final ProviderRepository providerRepository;

    public boolean isSameUser(Long targetUserId, Authentication authentication) {
        AuthenticatedUserPrincipal principal = extractPrincipal(authentication);
        return principal != null && targetUserId != null && targetUserId.equals(principal.userId());
    }

    public boolean isOwner(Long providerId, Authentication authentication) {
        AuthenticatedUserPrincipal principal = extractPrincipal(authentication);
        if (principal == null || providerId == null) {
            return false;
        }
        return providerRepository.findById(providerId)
                .map(provider -> principal.userId().equals(provider.getUserId()))
                .orElse(false);
    }

    private AuthenticatedUserPrincipal extractPrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUserPrincipal principal) {
            return principal;
        }
        return null;
    }
}
