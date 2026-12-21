package com.ponteTrack.ponteTrack.service;

import com.ponteTrack.ponteTrack.dto.admin.UpdateStatutCompteRequest;
import com.ponteTrack.ponteTrack.dto.audit.JournalAuditResponse;
import com.ponteTrack.ponteTrack.dto.employe.CreateEmployeRequest;
import com.ponteTrack.ponteTrack.dto.employe.EmployeResponse;
import com.ponteTrack.ponteTrack.dto.employe.UpdateEmployeRequest;
import com.ponteTrack.ponteTrack.entity.AffectationFerme;
import com.ponteTrack.ponteTrack.entity.Ferme;
import com.ponteTrack.ponteTrack.entity.JournalAudit;
import com.ponteTrack.ponteTrack.entity.Utilisateur;
import com.ponteTrack.ponteTrack.entity.enums.Role;
import com.ponteTrack.ponteTrack.exception.ApiException;
import com.ponteTrack.ponteTrack.repository.*;
import com.ponteTrack.ponteTrack.security.ClientIpResolver;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class EmployeService {

    /**
     * Sécurité anti-élévation de privilèges : un Propriétaire ne peut créer/assigner
     * que des rôles employés de ferme (jamais SUPER_ADMIN ni PROPRIETAIRE).
     */
    private static final Set<Role> ROLES_AUTORISES_EMPLOYE = EnumSet.of(
            Role.CHEF_ELEVAGE,
            Role.AGENT_TERRAIN,
            Role.COMMERCIAL
    );

    private final FermeRepository fermeRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final AffectationFermeRepository affectationFermeRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JournalAuditRepository journalAuditRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    @Transactional
    public EmployeResponse createEmploye(
            Long fermeId,
            CreateEmployeRequest request,
            CustomUserDetails proprietaireDetails,
            HttpServletRequest httpRequest
    ) {
        validateEmployeRole(request.role());

        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        String email = request.email().trim().toLowerCase();
        if (utilisateurRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Un compte avec cette adresse email existe déjà.");
        }

        Utilisateur employe = Utilisateur.builder()
                .nom(request.nom().trim())
                .prenom(request.prenom().trim())
                .email(email)
                .telephone(request.telephone() != null ? request.telephone().trim() : null)
                .motDePasseHash(passwordEncoder.encode(request.motDePasse()))
                .role(request.role())
                .actif(true)
                .build();
        employe = utilisateurRepository.save(employe);

        AffectationFerme affectation = AffectationFerme.builder()
                .ferme(ferme)
                .utilisateur(employe)
                .actif(true)
                .build();
        affectation = affectationFermeRepository.save(affectation);

        auditService.enregistrer(
                ferme,
                loadActor(proprietaireDetails),
                "EMPLOYE_CREATED",
                "Utilisateur",
                employe.getId(),
                null,
                "email=" + employe.getEmail() + ", role=" + employe.getRole(),
                ClientIpResolver.resolve(httpRequest)
        );

        return toEmployeResponse(affectation);
    }

    @Transactional(readOnly = true)
    public List<EmployeResponse> listEmployes(Long fermeId) {
        return affectationFermeRepository.findByFermeId(fermeId).stream()
                .filter(aff -> ROLES_AUTORISES_EMPLOYE.contains(aff.getUtilisateur().getRole()))
                .map(this::toEmployeResponse)
                .toList();
    }

    @Transactional
    public EmployeResponse updateEmploye(
            Long fermeId,
            Long employeId,
            UpdateEmployeRequest request,
            CustomUserDetails proprietaireDetails,
            HttpServletRequest httpRequest
    ) {
        validateEmployeRole(request.role());

        AffectationFerme affectation = affectationFermeRepository
                .findByFermeIdAndUtilisateurId(fermeId, employeId)
                .orElseThrow(() -> ApiException.notFound("Employé introuvable dans cette ferme."));

        Utilisateur employe = affectation.getUtilisateur();
        if (!ROLES_AUTORISES_EMPLOYE.contains(employe.getRole())) {
            throw ApiException.forbidden("Vous ne pouvez pas modifier ce compte depuis la gestion des employés.");
        }

        String oldVal = "nom=" + employe.getNom() + ", prenom=" + employe.getPrenom() + ", role=" + employe.getRole();
        employe.setNom(request.nom().trim());
        employe.setPrenom(request.prenom().trim());
        employe.setTelephone(request.telephone() != null ? request.telephone().trim() : null);
        employe.setRole(request.role());
        utilisateurRepository.save(employe);

        auditService.enregistrer(
                affectation.getFerme(),
                loadActor(proprietaireDetails),
                "EMPLOYE_UPDATED",
                "Utilisateur",
                employe.getId(),
                oldVal,
                "nom=" + employe.getNom() + ", prenom=" + employe.getPrenom() + ", role=" + employe.getRole(),
                ClientIpResolver.resolve(httpRequest)
        );

        return toEmployeResponse(affectation);
    }

    @Transactional
    public EmployeResponse updateStatutEmploye(
            Long fermeId,
            Long employeId,
            UpdateStatutCompteRequest request,
            CustomUserDetails proprietaireDetails,
            HttpServletRequest httpRequest
    ) {
        AffectationFerme affectation = affectationFermeRepository
                .findByFermeIdAndUtilisateurId(fermeId, employeId)
                .orElseThrow(() -> ApiException.notFound("Employé introuvable dans cette ferme."));

        Utilisateur employe = affectation.getUtilisateur();
        if (!ROLES_AUTORISES_EMPLOYE.contains(employe.getRole())) {
            throw ApiException.forbidden("Vous ne pouvez pas modifier le statut de ce compte.");
        }

        boolean ancienStatut = Boolean.TRUE.equals(employe.getActif());
        employe.setActif(request.actif());
        affectation.setActif(request.actif());

        if (Boolean.TRUE.equals(request.actif())) {
            employe.setFailedLoginAttempts(0);
            employe.setLockedUntil(null);
        } else {
            // Départ / désactivation : révoquer immédiatement toutes les sessions de l'employé
            refreshTokenRepository.revokeAllByUtilisateurId(employe.getId());
        }

        utilisateurRepository.save(employe);
        affectationFermeRepository.save(affectation);

        auditService.enregistrer(
                affectation.getFerme(),
                loadActor(proprietaireDetails),
                Boolean.TRUE.equals(request.actif()) ? "EMPLOYE_ACTIVATED" : "EMPLOYE_DEACTIVATED",
                "Utilisateur",
                employe.getId(),
                "actif=" + ancienStatut,
                "actif=" + employe.getActif() + " (" + employe.getEmail() + ")",
                ClientIpResolver.resolve(httpRequest)
        );

        return toEmployeResponse(affectation);
    }

    @Transactional(readOnly = true)
    public Page<JournalAuditResponse> getAuditFerme(Long fermeId, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(Math.max(page, 0), safeSize);
        return journalAuditRepository.findByFermeIdOrderByDateActionDesc(fermeId, pageable)
                .map(this::toAuditResponse);
    }

    private void validateEmployeRole(Role role) {
        if (role == null || !ROLES_AUTORISES_EMPLOYE.contains(role)) {
            throw ApiException.forbidden(
                    "Rôle non autorisé. Un propriétaire peut uniquement attribuer : CHEF_ELEVAGE, AGENT_TERRAIN ou COMMERCIAL."
            );
        }
    }

    private Utilisateur loadActor(CustomUserDetails details) {
        return utilisateurRepository.findById(details.getId()).orElse(null);
    }

    private EmployeResponse toEmployeResponse(AffectationFerme aff) {
        Utilisateur u = aff.getUtilisateur();
        return new EmployeResponse(
                u.getId(),
                u.getNom(),
                u.getPrenom(),
                u.getEmail(),
                u.getTelephone(),
                u.getRole(),
                Boolean.TRUE.equals(u.getActif()),
                Boolean.TRUE.equals(aff.getActif()),
                aff.getDateAffectation(),
                u.getLastLoginAt()
        );
    }

    private JournalAuditResponse toAuditResponse(JournalAudit a) {
        return new JournalAuditResponse(
                a.getId(),
                a.getFerme() != null ? a.getFerme().getId() : null,
                a.getUtilisateur() != null ? a.getUtilisateur().getId() : null,
                a.getUtilisateur() != null ? a.getUtilisateur().getEmail() : null,
                a.getAction(),
                a.getEntite(),
                a.getEntiteId(),
                a.getAncienneValeur(),
                a.getNouvelleValeur(),
                a.getIpAddress(),
                a.getDateAction()
        );
    }
}
