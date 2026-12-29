package com.ponteTrack.ponteTrack.service;

import com.ponteTrack.ponteTrack.dto.admin.*;
import com.ponteTrack.ponteTrack.dto.audit.JournalAuditResponse;
import com.ponteTrack.ponteTrack.dto.auth.FermeResumeDto;
import com.ponteTrack.ponteTrack.entity.AffectationFerme;
import com.ponteTrack.ponteTrack.entity.Ferme;
import com.ponteTrack.ponteTrack.entity.PaiementAbonnement;
import com.ponteTrack.ponteTrack.entity.StockOeuf;
import com.ponteTrack.ponteTrack.entity.Utilisateur;
import com.ponteTrack.ponteTrack.entity.enums.CategorieOeuf;
import com.ponteTrack.ponteTrack.entity.enums.Role;
import com.ponteTrack.ponteTrack.entity.enums.StatutAbonnement;
import com.ponteTrack.ponteTrack.entity.enums.StatutFerme;
import com.ponteTrack.ponteTrack.exception.ApiException;
import com.ponteTrack.ponteTrack.repository.*;
import com.ponteTrack.ponteTrack.security.ClientIpResolver;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AdminFermeService {

    private static final Set<Role> ROLES_EMPLOYES = EnumSet.of(
            Role.CHEF_ELEVAGE,
            Role.AGENT_TERRAIN,
            Role.COMMERCIAL
    );

    private final FermeRepository fermeRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final AffectationFermeRepository affectationFermeRepository;
    private final StockOeufRepository stockOeufRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final LotRepository lotRepository;
    private final JournalAuditRepository journalAuditRepository;
    private final PaiementAbonnementRepository paiementAbonnementRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    @Transactional
    public FermeResponse createFerme(
            CreateFermeRequest request,
            CustomUserDetails adminDetails,
            HttpServletRequest httpRequest
    ) {
        String nom = request.nom().trim();
        if (fermeRepository.existsByNomIgnoreCase(nom)) {
            throw ApiException.conflict("Une ferme portant ce nom existe déjà.");
        }

        BigDecimal tarifMensuel = request.montantMensuelAbonnement() != null
                ? request.montantMensuelAbonnement()
                : Ferme.TARIF_MENSUEL_DEFAUT;
        LocalDate debutAbo = LocalDate.now();
        int moisPayes = request.moisInitiauxPayes() != null ? request.moisInitiauxPayes() : 0;
        int joursEssai = request.joursEssaiGratuit() != null ? request.joursEssaiGratuit() : 14;
        boolean essai = moisPayes <= 0;
        LocalDate finAbo = essai ? debutAbo.plusDays(Math.max(joursEssai, 1)) : debutAbo.plusMonths(moisPayes);

        Ferme ferme = Ferme.builder()
                .nom(nom)
                .localisation(request.localisation() != null ? request.localisation().trim() : null)
                .telephone(request.telephone() != null ? request.telephone().trim() : null)
                .nbAlveolesParCarton(request.nbAlveolesParCarton() != null ? request.nbAlveolesParCarton() : 12)
                .statut(StatutFerme.ACTIF)
                .dateDebutAbonnement(debutAbo)
                .dateFinAbonnement(finAbo)
                .enEssaiGratuit(essai)
                .montantMensuelAbonnement(tarifMensuel)
                .build();
        ferme = fermeRepository.save(ferme);

        Utilisateur admin = loadAdmin(adminDetails);

        if (!essai) {
            BigDecimal montantInitial = tarifMensuel.multiply(BigDecimal.valueOf(moisPayes));
            String mode = (request.modePaiementInitial() != null && !request.modePaiementInitial().isBlank())
                    ? request.modePaiementInitial().trim().toUpperCase()
                    : "ESPECES";
            paiementAbonnementRepository.save(PaiementAbonnement.builder()
                    .ferme(ferme)
                    .enregistrePar(admin)
                    .nombreMois(moisPayes)
                    .montant(montantInitial)
                    .modePaiement(mode)
                    .referenceTransaction(request.referencePaiementInitial() != null ? request.referencePaiementInitial().trim() : null)
                    .note("Activation initiale de l'abonnement")
                    .dateDebutPeriode(debutAbo)
                    .dateFinPeriode(finAbo)
                    .build());
        }

        // Initialiser les 4 catégories de stock d'œufs à 0 pour la nouvelle ferme
        for (CategorieOeuf cat : CategorieOeuf.values()) {
            stockOeufRepository.save(StockOeuf.builder()
                    .ferme(ferme)
                    .categorie(cat)
                    .quantiteUnites(0)
                    .prixUnite(BigDecimal.ZERO)
                    .prixAlveole30(BigDecimal.ZERO)
                    .prixCarton(BigDecimal.ZERO)
                    .build());
        }

        auditService.enregistrer(
                ferme,
                admin,
                "FERME_CREATED",
                "Ferme",
                ferme.getId(),
                null,
                "nom=" + ferme.getNom() + ", aboFin=" + finAbo + (essai ? " (essai)" : " (" + moisPayes + " mois)"),
                ClientIpResolver.resolve(httpRequest)
        );

        return toFermeResponse(ferme);
    }

    @Transactional
    public List<FermeResponse> listFermes() {
        verifierAbonnementsExpires();
        return fermeRepository.findAll().stream()
                .map(this::toFermeResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public FermeResponse getFerme(Long fermeId) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));
        return toFermeResponse(ferme);
    }

    @Transactional
    public FermeResponse updateFerme(
            Long fermeId,
            CreateFermeRequest request,
            CustomUserDetails adminDetails,
            HttpServletRequest httpRequest
    ) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        String oldState = "nom=" + ferme.getNom() + ", loc=" + ferme.getLocalisation() + ", tel=" + ferme.getTelephone();
        String newNom = request.nom().trim();
        if (!ferme.getNom().equalsIgnoreCase(newNom) && fermeRepository.existsByNomIgnoreCase(newNom)) {
            throw ApiException.conflict("Une autre ferme porte déjà ce nom.");
        }

        ferme.setNom(newNom);
        ferme.setLocalisation(request.localisation() != null ? request.localisation().trim() : null);
        ferme.setTelephone(request.telephone() != null ? request.telephone().trim() : null);
        if (request.nbAlveolesParCarton() != null) {
            ferme.setNbAlveolesParCarton(request.nbAlveolesParCarton());
        }
        ferme = fermeRepository.save(ferme);

        auditService.enregistrer(
                ferme,
                loadAdmin(adminDetails),
                "FERME_UPDATED",
                "Ferme",
                ferme.getId(),
                oldState,
                "nom=" + ferme.getNom() + ", loc=" + ferme.getLocalisation() + ", tel=" + ferme.getTelephone(),
                ClientIpResolver.resolve(httpRequest)
        );

        return toFermeResponse(ferme);
    }

    @Transactional
    public FermeResponse updateStatutFerme(
            Long fermeId,
            UpdateStatutFermeRequest request,
            CustomUserDetails adminDetails,
            HttpServletRequest httpRequest
    ) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        StatutFerme ancienStatut = ferme.getStatut();
        ferme.setStatut(request.statut());
        ferme = fermeRepository.save(ferme);

        // En cas de suspension, révoquer immédiatement les refresh tokens des utilisateurs de cette ferme
        if (request.statut() == StatutFerme.SUSPENDU) {
            List<AffectationFerme> affectations = affectationFermeRepository.findByFermeIdAndActifTrue(fermeId);
            for (AffectationFerme aff : affectations) {
                refreshTokenRepository.revokeAllByUtilisateurId(aff.getUtilisateur().getId());
            }
        }

        auditService.enregistrer(
                ferme,
                loadAdmin(adminDetails),
                "FERME_STATUT_CHANGED",
                "Ferme",
                ferme.getId(),
                ancienStatut.name(),
                ferme.getStatut().name(),
                ClientIpResolver.resolve(httpRequest)
        );

        return toFermeResponse(ferme);
    }

    @Transactional
    public ProprietaireResponse createProprietaire(
            CreateProprietaireRequest request,
            CustomUserDetails adminDetails,
            HttpServletRequest httpRequest
    ) {
        String email = request.email().trim().toLowerCase();
        if (utilisateurRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("Un compte avec cette adresse email existe déjà.");
        }

        Utilisateur proprietaire = Utilisateur.builder()
                .nom(request.nom().trim())
                .prenom(request.prenom().trim())
                .email(email)
                .telephone(request.telephone() != null ? request.telephone().trim() : null)
                .motDePasseHash(passwordEncoder.encode(request.motDePasse()))
                .role(Role.PROPRIETAIRE)
                .actif(true)
                .build();
        proprietaire = utilisateurRepository.save(proprietaire);

        if (request.fermeIds() != null) {
            for (Long fermeId : request.fermeIds()) {
                Ferme ferme = fermeRepository.findById(fermeId)
                        .orElseThrow(() -> ApiException.notFound("Ferme introuvable (id=" + fermeId + ")."));
                affectationFermeRepository.save(AffectationFerme.builder()
                        .ferme(ferme)
                        .utilisateur(proprietaire)
                        .actif(true)
                        .build());
            }
        }

        auditService.enregistrer(
                null,
                loadAdmin(adminDetails),
                "PROPRIETAIRE_CREATED",
                "Utilisateur",
                proprietaire.getId(),
                null,
                "email=" + proprietaire.getEmail() + ", fermes=" + request.fermeIds(),
                ClientIpResolver.resolve(httpRequest)
        );

        return toProprietaireResponse(proprietaire);
    }

    @Transactional(readOnly = true)
    public List<ProprietaireResponse> listProprietaires() {
        return utilisateurRepository.findByRole(Role.PROPRIETAIRE).stream()
                .map(this::toProprietaireResponse)
                .toList();
    }

    @Transactional
    public FermeResponse assignProprietaireToFerme(
            Long fermeId,
            Long proprietaireId,
            CustomUserDetails adminDetails,
            HttpServletRequest httpRequest
    ) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));
        Utilisateur proprietaire = utilisateurRepository.findById(proprietaireId)
                .orElseThrow(() -> ApiException.notFound("Propriétaire introuvable."));

        if (proprietaire.getRole() != Role.PROPRIETAIRE) {
            throw ApiException.badRequest("L'utilisateur spécifié n'a pas le rôle PROPRIETAIRE.");
        }

        AffectationFerme affectation = affectationFermeRepository
                .findByFermeIdAndUtilisateurId(fermeId, proprietaireId)
                .orElseGet(() -> AffectationFerme.builder()
                        .ferme(ferme)
                        .utilisateur(proprietaire)
                        .build());
        affectation.setActif(true);
        affectationFermeRepository.save(affectation);

        auditService.enregistrer(
                ferme,
                loadAdmin(adminDetails),
                "PROPRIETAIRE_ASSIGNED",
                "AffectationFerme",
                affectation.getId(),
                null,
                "proprietaire=" + proprietaire.getEmail() + " -> ferme=" + ferme.getNom(),
                ClientIpResolver.resolve(httpRequest)
        );

        return toFermeResponse(ferme);
    }

    @Transactional
    public FermeResponse unassignProprietaireFromFerme(
            Long fermeId,
            Long proprietaireId,
            CustomUserDetails adminDetails,
            HttpServletRequest httpRequest
    ) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));
        AffectationFerme affectation = affectationFermeRepository
                .findByFermeIdAndUtilisateurId(fermeId, proprietaireId)
                .orElseThrow(() -> ApiException.notFound("Ce propriétaire n'est pas affecté à cette ferme."));

        affectation.setActif(false);
        affectationFermeRepository.save(affectation);
        refreshTokenRepository.revokeAllByUtilisateurId(proprietaireId);

        auditService.enregistrer(
                ferme,
                loadAdmin(adminDetails),
                "PROPRIETAIRE_UNASSIGNED",
                "AffectationFerme",
                affectation.getId(),
                "actif=true",
                "actif=false (proprietaireId=" + proprietaireId + ")",
                ClientIpResolver.resolve(httpRequest)
        );

        return toFermeResponse(ferme);
    }

    @Transactional
    public UtilisateurResumeDto updateCompteStatut(
            Long userId,
            UpdateStatutCompteRequest request,
            CustomUserDetails adminDetails,
            HttpServletRequest httpRequest
    ) {
        if (userId.equals(adminDetails.getId())) {
            throw ApiException.badRequest("Un Super Admin ne peut pas bloquer son propre compte.");
        }

        Utilisateur user = utilisateurRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("Utilisateur introuvable."));

        boolean ancienStatut = Boolean.TRUE.equals(user.getActif());
        user.setActif(request.actif());
        if (Boolean.TRUE.equals(request.actif())) {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
        } else {
            refreshTokenRepository.revokeAllByUtilisateurId(user.getId());
        }
        user = utilisateurRepository.save(user);

        auditService.enregistrer(
                null,
                loadAdmin(adminDetails),
                Boolean.TRUE.equals(request.actif()) ? "USER_ACTIVATED" : "USER_BLOCKED",
                "Utilisateur",
                user.getId(),
                "actif=" + ancienStatut,
                "actif=" + user.getActif() + " (" + user.getEmail() + ")",
                ClientIpResolver.resolve(httpRequest)
        );

        return toUserResume(user);
    }

    @Transactional
    public PlatformStatsResponse getPlatformStats() {
        verifierAbonnementsExpires();
        List<Ferme> allFermes = fermeRepository.findAll();
        long totalFermes = allFermes.size();
        long actives = allFermes.stream().filter(f -> f.getStatut() == StatutFerme.ACTIF).count();
        long suspendues = allFermes.stream().filter(f -> f.getStatut() == StatutFerme.SUSPENDU).count();
        long expirantBientot = allFermes.stream()
                .filter(f -> f.getStatutAbonnement() == StatutAbonnement.EXPIRE_BIENTOT)
                .count();
        long graceOuExpires = allFermes.stream()
                .filter(f -> f.getStatutAbonnement() == StatutAbonnement.GRACE
                        || f.getStatutAbonnement() == StatutAbonnement.EXPIRE)
                .count();

        long proprietaires = utilisateurRepository.findByRole(Role.PROPRIETAIRE).size();
        long employes = utilisateurRepository.findAll().stream()
                .filter(u -> ROLES_EMPLOYES.contains(u.getRole()))
                .count();
        long totalLots = lotRepository.count();

        Instant debutMois = LocalDate.now().withDayOfMonth(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant finMois = LocalDate.now().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        BigDecimal revenusMois = paiementAbonnementRepository.findByDatePaiementBetween(debutMois, finMois).stream()
                .map(PaiementAbonnement::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal revenusTotal = paiementAbonnementRepository.findAll().stream()
                .map(PaiementAbonnement::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new PlatformStatsResponse(
                totalFermes,
                actives,
                suspendues,
                proprietaires,
                employes,
                totalLots,
                expirantBientot,
                graceOuExpires,
                revenusMois,
                revenusTotal
        );
    }

    // =========================================================================
    // ABONNEMENTS MENSUELS SAAS (Validation manuelle Super Admin + Auto-expiration)
    // =========================================================================

    @Transactional
    public FermeResponse renouvelerAbonnement(
            Long fermeId,
            RenouvelerAbonnementRequest request,
            CustomUserDetails adminDetails,
            HttpServletRequest httpRequest
    ) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        if (request.nouveauTarifMensuel() != null) {
            ferme.setMontantMensuelAbonnement(request.nouveauTarifMensuel());
        }

        BigDecimal tarifMensuel = ferme.getMontantMensuelEffectif();
        int mois = request.nombreMois();
        BigDecimal montantEncaisse = request.montant() != null
                ? request.montant()
                : tarifMensuel.multiply(BigDecimal.valueOf(mois));

        LocalDate today = LocalDate.now();
        LocalDate ancienneFin = ferme.getDateFinAbonnement();
        LocalDate baseDebut = (ancienneFin != null && ancienneFin.isAfter(today)) ? ancienneFin : today;
        LocalDate nouvelleFin = baseDebut.plusMonths(mois);

        if (ferme.getDateDebutAbonnement() == null) {
            ferme.setDateDebutAbonnement(today);
        }
        ferme.setDateFinAbonnement(nouvelleFin);
        ferme.setEnEssaiGratuit(false);
        ferme.setStatut(StatutFerme.ACTIF);
        ferme = fermeRepository.save(ferme);

        Utilisateur admin = loadAdmin(adminDetails);
        PaiementAbonnement paiement = PaiementAbonnement.builder()
                .ferme(ferme)
                .enregistrePar(admin)
                .nombreMois(mois)
                .montant(montantEncaisse)
                .modePaiement(request.modePaiement().trim().toUpperCase())
                .referenceTransaction(request.referenceTransaction() != null ? request.referenceTransaction().trim() : null)
                .note(request.note() != null ? request.note().trim() : null)
                .dateDebutPeriode(baseDebut)
                .dateFinPeriode(nouvelleFin)
                .build();
        paiementAbonnementRepository.save(paiement);

        auditService.enregistrer(
                ferme,
                admin,
                "ABONNEMENT_RENOUVELE",
                "Ferme",
                ferme.getId(),
                ancienneFin != null ? "fin=" + ancienneFin : "aucun",
                "+" + mois + " mois (" + montantEncaisse.toPlainString() + " FCFA via "
                        + paiement.getModePaiement() + ") -> expire le " + nouvelleFin,
                ClientIpResolver.resolve(httpRequest)
        );

        return toFermeResponse(ferme);
    }

    @Transactional
    public FermeResponse updateTarifAbonnement(
            Long fermeId,
            UpdateTarifAbonnementRequest request,
            CustomUserDetails adminDetails,
            HttpServletRequest httpRequest
    ) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        String oldVal = "tarif=" + ferme.getMontantMensuelEffectif() + ", fin=" + ferme.getDateFinAbonnement();
        if (request.montantMensuelAbonnement() != null) {
            ferme.setMontantMensuelAbonnement(request.montantMensuelAbonnement());
        }
        if (request.dateFinAbonnement() != null) {
            ferme.setDateFinAbonnement(request.dateFinAbonnement());
            if (ferme.getStatut() == StatutFerme.SUSPENDU
                    && ferme.getStatutAbonnement() != StatutAbonnement.EXPIRE) {
                ferme.setStatut(StatutFerme.ACTIF);
            }
        }
        ferme = fermeRepository.save(ferme);

        auditService.enregistrer(
                ferme,
                loadAdmin(adminDetails),
                "ABONNEMENT_TARIF_MODIFIE",
                "Ferme",
                ferme.getId(),
                oldVal,
                "tarif=" + ferme.getMontantMensuelEffectif() + ", fin=" + ferme.getDateFinAbonnement(),
                ClientIpResolver.resolve(httpRequest)
        );

        return toFermeResponse(ferme);
    }

    @Transactional(readOnly = true)
    public List<PaiementAbonnementResponse> listPaiementsAbonnement(Long fermeId) {
        List<PaiementAbonnement> list = fermeId != null
                ? paiementAbonnementRepository.findByFermeIdOrderByDatePaiementDesc(fermeId)
                : paiementAbonnementRepository.findAllByOrderByDatePaiementDesc();
        return list.stream().map(this::toPaiementAboResponse).toList();
    }

    /**
     * Suspend automatiquement toute ferme active dont l'abonnement a dépassé la période de grâce (3 jours).
     */
    @Transactional
    public int verifierAbonnementsExpires() {
        List<Ferme> actives = fermeRepository.findByStatut(StatutFerme.ACTIF);
        int suspendues = 0;
        for (Ferme f : actives) {
            if (f.getStatutAbonnement() == StatutAbonnement.EXPIRE) {
                f.setStatut(StatutFerme.SUSPENDU);
                fermeRepository.save(f);
                auditService.enregistrer(
                        f,
                        null,
                        "ABONNEMENT_EXPIRE_SUSPENSION",
                        "Ferme",
                        f.getId(),
                        "ACTIF",
                        "SUSPENDU automatiquement (expiré le " + f.getDateFinAbonnement() + ", délai de grâce 3j dépassé)",
                        "system"
                );
                suspendues++;
            }
        }
        return suspendues;
    }

    private PaiementAbonnementResponse toPaiementAboResponse(PaiementAbonnement p) {
        return new PaiementAbonnementResponse(
                p.getId(),
                p.getFerme().getId(),
                p.getFerme().getNom(),
                p.getNombreMois(),
                p.getMontant(),
                p.getModePaiement(),
                p.getReferenceTransaction(),
                p.getNote(),
                p.getDateDebutPeriode(),
                p.getDateFinPeriode(),
                p.getDatePaiement(),
                p.getEnregistrePar() != null ? p.getEnregistrePar().getEmail() : "Système"
        );
    }

    @Transactional(readOnly = true)
    public Page<JournalAuditResponse> getGlobalAudit(int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        return journalAuditRepository
                .findAllByOrderByDateActionDesc(PageRequest.of(Math.max(page, 0), safeSize))
                .map(j -> new JournalAuditResponse(
                        j.getId(),
                        j.getFerme() != null ? j.getFerme().getId() : null,
                        j.getUtilisateur() != null ? j.getUtilisateur().getId() : null,
                        j.getUtilisateur() != null ? j.getUtilisateur().getEmail() : null,
                        j.getAction(),
                        j.getEntite(),
                        j.getEntiteId(),
                        j.getAncienneValeur(),
                        j.getNouvelleValeur(),
                        j.getIpAddress(),
                        j.getDateAction()
                ));
    }

    private Utilisateur loadAdmin(CustomUserDetails details) {
        return utilisateurRepository.findById(details.getId()).orElse(null);
    }

    private FermeResponse toFermeResponse(Ferme ferme) {
        List<AffectationFerme> affectations = affectationFermeRepository.findByFermeIdAndActifTrue(ferme.getId());

        List<UtilisateurResumeDto> proprietaires = affectations.stream()
                .map(AffectationFerme::getUtilisateur)
                .filter(u -> u.getRole() == Role.PROPRIETAIRE)
                .map(this::toUserResume)
                .toList();

        long employesActifs = affectations.stream()
                .map(AffectationFerme::getUtilisateur)
                .filter(u -> ROLES_EMPLOYES.contains(u.getRole()) && Boolean.TRUE.equals(u.getActif()))
                .count();

        return new FermeResponse(
                ferme.getId(),
                ferme.getNom(),
                ferme.getLocalisation(),
                ferme.getTelephone(),
                ferme.getStatut(),
                ferme.getNbAlveolesParCarton(),
                ferme.getDateCreation(),
                proprietaires,
                employesActifs,
                ferme.getDateDebutAbonnement(),
                ferme.getDateFinAbonnement(),
                Boolean.TRUE.equals(ferme.getEnEssaiGratuit()),
                ferme.getMontantMensuelEffectif(),
                ferme.getStatutAbonnement(),
                ferme.getJoursRestantsAbonnement()
        );
    }

    private ProprietaireResponse toProprietaireResponse(Utilisateur u) {
        List<FermeResumeDto> fermes = affectationFermeRepository.findByUtilisateurIdAndActifTrue(u.getId()).stream()
                .map(AffectationFerme::getFerme)
                .map(FermeResumeDto::from)
                .toList();

        return new ProprietaireResponse(
                u.getId(),
                u.getNom(),
                u.getPrenom(),
                u.getEmail(),
                u.getTelephone(),
                Boolean.TRUE.equals(u.getActif()),
                u.getDateCreation(),
                fermes
        );
    }

    private UtilisateurResumeDto toUserResume(Utilisateur u) {
        return new UtilisateurResumeDto(
                u.getId(),
                u.getNom(),
                u.getPrenom(),
                u.getEmail(),
                u.getTelephone(),
                u.getRole(),
                Boolean.TRUE.equals(u.getActif())
        );
    }
}
