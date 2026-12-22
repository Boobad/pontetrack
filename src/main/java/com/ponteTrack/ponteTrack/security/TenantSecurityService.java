package com.ponteTrack.ponteTrack.security;

import com.ponteTrack.ponteTrack.entity.enums.Role;
import com.ponteTrack.ponteTrack.repository.AffectationFermeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * Garde d'isolation stricte Multi-Fermes (Multi-Tenancy) utilisable dans @PreAuthorize.
 * Vérifie en temps réel en base que l'utilisateur a bien un accès actif à une ferme NON suspendue.
 */
@Component("tenantSecurity")
@RequiredArgsConstructor
public class TenantSecurityService {

    private final AffectationFermeRepository affectationFermeRepository;

    public boolean canAccessFerme(Long fermeId) {
        if (fermeId == null) {
            return false;
        }
        CustomUserDetails user = currentUser();
        if (user == null || !user.isEnabled() || !user.isAccountNonLocked()) {
            return false;
        }
        // Isolation stricte multi-fermes : seul un membre activement affecté à cette ferme active y a accès
        if (user.getRole() == Role.SUPER_ADMIN) {
            return false;
        }
        return affectationFermeRepository.hasActiveAccess(fermeId, user.getId());
    }

    public boolean hasFermeRole(Long fermeId, String... allowedRoles) {
        if (!canAccessFerme(fermeId)) {
            return false;
        }
        CustomUserDetails user = currentUser();
        if (user == null) {
            return false;
        }
        return Arrays.stream(allowedRoles)
                .anyMatch(r -> user.getRole().name().equalsIgnoreCase(r));
    }

    public CustomUserDetails currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        if (auth.getPrincipal() instanceof CustomUserDetails details) {
            return details;
        }
        return null;
    }
}
