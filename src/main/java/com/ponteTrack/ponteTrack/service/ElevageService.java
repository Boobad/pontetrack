package com.ponteTrack.ponteTrack.service;

import com.ponteTrack.ponteTrack.dto.elevage.*;
import com.ponteTrack.ponteTrack.entity.*;
import com.ponteTrack.ponteTrack.entity.enums.PhaseLot;
import com.ponteTrack.ponteTrack.entity.enums.SeveriteAlerte;
import com.ponteTrack.ponteTrack.entity.enums.StatutBatiment;
import com.ponteTrack.ponteTrack.entity.enums.TypeAlerte;
import com.ponteTrack.ponteTrack.exception.ApiException;
import com.ponteTrack.ponteTrack.repository.*;
import com.ponteTrack.ponteTrack.security.ClientIpResolver;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ElevageService {

    private final FermeRepository fermeRepository;
    private final BatimentRepository batimentRepository;
    private final SoucheRepository soucheRepository;
    private final NormePonteRepository normePonteRepository;
    private final LotRepository lotRepository;
    private final AlerteRepository alerteRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final AuditService auditService;

    // =========================================================================
    // RÈGLE MÉTIER : CAPACITÉ DYNAMIQUE PAR ÂGE DES SUJETS
    // - < 4 semaines (< 1 mois)       : 4 × capacité adulte du bâtiment (ex: 8000 pour 2000)
    // - 4 à 7 semaines (1 à 2 mois)   : 2 × capacité adulte du bâtiment (ex: 4000 pour 2000)
    // - >= 8 semaines (2 mois et +)   : 1 × capacité adulte du bâtiment (ex: 2000 pour 2000)
    // =========================================================================

    public static int calculerCapaciteAutorisee(int capaciteAdulte, int ageSemaines) {
        if (ageSemaines < 4) {
            return capaciteAdulte * 4;
        }
        if (ageSemaines < 8) {
            return capaciteAdulte * 2;
        }
        return capaciteAdulte;
    }

    public static String libelleTrancheAge(int ageSemaines) {
        if (ageSemaines < 4) {
            return "moins d'1 mois (×4)";
        }
        if (ageSemaines < 8) {
            return "entre 1 et 2 mois (×2)";
        }
        return "2 mois et plus (×1, capacité adulte)";
    }

    // =========================================================================
    // SOUCHES & NORMES DE PONTE
    // =========================================================================

    @Transactional(readOnly = true)
    public List<SoucheResponse> listSouches() {
        return soucheRepository.findAll().stream()
                .map(s -> {
                    List<SoucheResponse.NormePonteDto> normes = normePonteRepository
                            .findBySoucheIdOrderBySemaineAgeAsc(s.getId())
                            .stream()
                            .map(n -> new SoucheResponse.NormePonteDto(
                                    n.getSemaineAge(),
                                    n.getTauxPonteNormePct(),
                                    n.getConsoNormeG(),
                                    n.getMortaliteMaxPct()
                            ))
                            .toList();
                    return new SoucheResponse(s.getId(), s.getNom(), s.getDescription(), normes);
                })
                .toList();
    }

    // =========================================================================
    // BATIMENTS (POULAILLERS)
    // =========================================================================

    @Transactional
    public BatimentResponse createBatiment(Long fermeId, BatimentRequest request) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        String code = request.code().trim().toUpperCase();
        if (batimentRepository.existsByFermeIdAndCodeIgnoreCase(fermeId, code)) {
            throw ApiException.conflict("Un bâtiment avec le code '" + code + "' existe déjà dans cette ferme.");
        }

        Batiment batiment = Batiment.builder()
                .ferme(ferme)
                .code(code)
                .nom(request.nom().trim())
                .capaciteMax(request.capaciteMax())
                .statut(request.statut() != null ? request.statut() : StatutBatiment.LIBRE)
                .build();
        batiment = batimentRepository.save(batiment);

        return toBatimentResponse(batiment);
    }

    @Transactional(readOnly = true)
    public List<BatimentResponse> listBatiments(Long fermeId) {
        return batimentRepository.findByFermeIdOrderByCodeAsc(fermeId).stream()
                .map(this::toBatimentResponse)
                .toList();
    }

    @Transactional
    public BatimentResponse updateBatiment(Long fermeId, Long batimentId, BatimentRequest request) {
        Batiment batiment = batimentRepository.findByIdAndFermeId(batimentId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Bâtiment introuvable dans cette ferme."));

        String newCode = request.code().trim().toUpperCase();
        if (!batiment.getCode().equalsIgnoreCase(newCode)
                && batimentRepository.existsByFermeIdAndCodeIgnoreCase(fermeId, newCode)) {
            throw ApiException.conflict("Un autre bâtiment porte déjà le code '" + newCode + "'.");
        }

        batiment.setCode(newCode);
        batiment.setNom(request.nom().trim());
        batiment.setCapaciteMax(request.capaciteMax());
        if (request.statut() != null) {
            batiment.setStatut(request.statut());
        }
        batiment = batimentRepository.save(batiment);
        return toBatimentResponse(batiment);
    }

    // =========================================================================
    // LOTS, CAPACITÉ PAR ÂGE & TRANSFERT ENTRE BÂTIMENTS
    // =========================================================================

    @Transactional
    public LotResponse createLot(
            Long fermeId,
            CreateLotRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        Batiment batiment = batimentRepository.findByIdAndFermeId(request.batimentId(), fermeId)
                .orElseThrow(() -> ApiException.notFound("Bâtiment introuvable dans cette ferme."));

        if (batiment.getStatut() == StatutBatiment.MAINTENANCE) {
            throw ApiException.conflict("Impossible de créer un lot dans un bâtiment en maintenance / nettoyage.");
        }

        int ageInitial = request.ageInitialSemaines();
        int ageActuelEstime = calculerAgeActuel(request.dateArrivee(), ageInitial, null);
        verifierCapaciteBatimentPourAjout(batiment, request.effectifInitial(), ageActuelEstime);

        Souche souche = soucheRepository.findById(request.soucheId())
                .orElseThrow(() -> ApiException.notFound("Souche introuvable."));

        String codeLot = request.codeLot().trim().toUpperCase();
        if (lotRepository.existsByFermeIdAndCodeLotIgnoreCase(fermeId, codeLot)) {
            throw ApiException.conflict("Un lot portant le code '" + codeLot + "' existe déjà dans cette ferme.");
        }

        Lot lot = Lot.builder()
                .ferme(ferme)
                .batiment(batiment)
                .souche(souche)
                .codeLot(codeLot)
                .dateArrivee(request.dateArrivee())
                .effectifInitial(request.effectifInitial())
                .effectifPresent(request.effectifInitial())
                .ageInitialSemaines(ageInitial)
                .fournisseur(request.fournisseur() != null ? request.fournisseur().trim() : null)
                .coutAchat(request.coutAchat() != null ? request.coutAchat() : BigDecimal.ZERO)
                .phase(PhaseLot.DEMARRAGE)
                .build();
        lot = lotRepository.save(lot);

        batiment.setStatut(StatutBatiment.OCCUPE);
        batimentRepository.save(batiment);

        auditService.enregistrer(
                ferme,
                loadActor(currentUser),
                "LOT_CREATED",
                "Lot",
                lot.getId(),
                null,
                "codeLot=" + lot.getCodeLot() + ", effectif=" + lot.getEffectifInitial()
                        + ", ageInit=" + ageInitial + "sem, souche=" + souche.getNom(),
                ClientIpResolver.resolve(httpRequest)
        );

        return toLotResponse(lot, calculerOccupantsBatiment(batiment.getId()));
    }

    /**
     * Transfère un nombre choisi de sujets (partiel ou total) d'un lot vers un autre bâtiment.
     * - Transfert partiel (ex: séparer 8000 poussins en 2×4000 à 1 mois, ou 4000 en 2×2000 à 2 mois) :
     *   diminue le lot source et crée un nouveau lot dans le bâtiment de destination.
     * - Transfert total : déplace le lot entier vers le nouveau bâtiment et libère l'ancien s'il est vide.
     */
    @Transactional
    public TransfertLotResponse transfererLot(
            Long fermeId,
            Long lotId,
            TransfertLotRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Lot lotSource = lotRepository.findByIdAndFermeId(lotId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Lot introuvable dans cette ferme."));

        if (lotSource.getPhase() == PhaseLot.CLOTURE) {
            throw ApiException.conflict("Impossible de transférer des sujets d'un lot clôturé.");
        }

        Batiment batimentSource = lotSource.getBatiment();
        Batiment batimentDest = batimentRepository.findByIdAndFermeId(request.batimentDestinationId(), fermeId)
                .orElseThrow(() -> ApiException.notFound("Bâtiment de destination introuvable dans cette ferme."));

        if (batimentDest.getId().equals(batimentSource.getId())) {
            throw ApiException.badRequest("Le bâtiment de destination doit être différent du bâtiment actuel.");
        }

        if (batimentDest.getStatut() == StatutBatiment.MAINTENANCE) {
            throw ApiException.conflict("Le bâtiment de destination est en nettoyage / maintenance.");
        }

        int quantite = request.quantite();
        if (quantite > lotSource.getEffectifPresent()) {
            throw ApiException.badRequest(
                    "Impossible de transférer " + quantite + " sujets : le lot "
                            + lotSource.getCodeLot() + " n'en compte actuellement que "
                            + lotSource.getEffectifPresent() + "."
            );
        }

        int ageActuel = calculerAgeActuel(lotSource.getDateArrivee(), lotSource.getAgeInitialSemaines(), null);
        verifierCapaciteBatimentPourAjout(batimentDest, quantite, ageActuel);

        boolean transfertTotal = (quantite == lotSource.getEffectifPresent());
        Lot lotDestination;
        String detailAudit;

        if (transfertTotal) {
            lotSource.setBatiment(batimentDest);
            lotSource = lotRepository.save(lotSource);
            lotDestination = lotSource;

            batimentDest.setStatut(StatutBatiment.OCCUPE);
            batimentRepository.save(batimentDest);

            if (!lotRepository.existsByBatimentIdAndPhaseNot(batimentSource.getId(), PhaseLot.CLOTURE)) {
                batimentSource.setStatut(StatutBatiment.LIBRE);
                batimentRepository.save(batimentSource);
            }

            detailAudit = "Transfert total de " + quantite + " sujets (" + lotSource.getCodeLot()
                    + ") de " + batimentSource.getCode() + " vers " + batimentDest.getCode();
        } else {
            String nouveauCode = resoudreCodeLotTransfert(fermeId, lotSource.getCodeLot(), request.nouveauCodeLot());

            // Répartition proportionnelle du coût d'achat pour garder des KPIs financiers exacts
            BigDecimal coutSource = lotSource.getCoutAchat() != null ? lotSource.getCoutAchat() : BigDecimal.ZERO;
            BigDecimal coutTransfere = BigDecimal.ZERO;
            if (coutSource.compareTo(BigDecimal.ZERO) > 0 && lotSource.getEffectifPresent() > 0) {
                coutTransfere = coutSource
                        .multiply(BigDecimal.valueOf(quantite))
                        .divide(BigDecimal.valueOf(lotSource.getEffectifPresent()), 2, RoundingMode.HALF_UP);
            }

            int nouvelEffectifSource = lotSource.getEffectifPresent() - quantite;
            int nouvelInitialSource = Math.max(nouvelEffectifSource, lotSource.getEffectifInitial() - quantite);
            lotSource.setEffectifPresent(nouvelEffectifSource);
            lotSource.setEffectifInitial(nouvelInitialSource);
            lotSource.setCoutAchat(coutSource.subtract(coutTransfere).max(BigDecimal.ZERO));
            lotSource = lotRepository.save(lotSource);

            lotDestination = Lot.builder()
                    .ferme(lotSource.getFerme())
                    .batiment(batimentDest)
                    .souche(lotSource.getSouche())
                    .codeLot(nouveauCode)
                    .dateArrivee(lotSource.getDateArrivee())
                    .effectifInitial(quantite)
                    .effectifPresent(quantite)
                    .ageInitialSemaines(lotSource.getAgeInitialSemaines())
                    .fournisseur(lotSource.getFournisseur())
                    .coutAchat(coutTransfere)
                    .phase(lotSource.getPhase())
                    .build();
            lotDestination = lotRepository.save(lotDestination);

            batimentDest.setStatut(StatutBatiment.OCCUPE);
            batimentRepository.save(batimentDest);

            detailAudit = "Transfert partiel de " + quantite + " sujets de " + lotSource.getCodeLot()
                    + " (" + batimentSource.getCode() + ") vers " + lotDestination.getCodeLot()
                    + " (" + batimentDest.getCode() + ")";
        }

        auditService.enregistrer(
                lotSource.getFerme(),
                loadActor(currentUser),
                "LOT_TRANSFERT",
                "Lot",
                lotSource.getId(),
                batimentSource.getCode(),
                detailAudit,
                ClientIpResolver.resolve(httpRequest)
        );

        int occSource = calculerOccupantsBatiment(batimentSource.getId());
        int occDest = calculerOccupantsBatiment(batimentDest.getId());

        return new TransfertLotResponse(
                toLotResponse(lotSource, occSource),
                toLotResponse(lotDestination, occDest),
                quantite,
                transfertTotal,
                detailAudit
        );
    }

    @Transactional
    public List<LotResponse> listLots(Long fermeId, boolean actifsSeulement) {
        // Génère automatiquement les alertes de séparation (1 mois / 2 mois) si nécessaire
        verifierAlertesCapacite(fermeId);

        List<Lot> lots = actifsSeulement
                ? lotRepository.findByFermeIdAndPhaseNot(fermeId, PhaseLot.CLOTURE)
                : lotRepository.findByFermeIdOrderByDateArriveeDesc(fermeId);

        Map<Long, Integer> occParBatiment = new HashMap<>();
        for (Lot l : lots) {
            if (l.getPhase() != PhaseLot.CLOTURE) {
                occParBatiment.merge(l.getBatiment().getId(), l.getEffectifPresent(), Integer::sum);
            }
        }

        return lots.stream()
                .map(l -> toLotResponse(l, occParBatiment.getOrDefault(l.getBatiment().getId(), l.getEffectifPresent())))
                .toList();
    }

    @Transactional(readOnly = true)
    public LotResponse getLot(Long fermeId, Long lotId) {
        Lot lot = lotRepository.findByIdAndFermeId(lotId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Lot introuvable dans cette ferme."));
        return toLotResponse(lot, calculerOccupantsBatiment(lot.getBatiment().getId()));
    }

    @Transactional
    public LotResponse updatePhaseLot(
            Long fermeId,
            Long lotId,
            UpdatePhaseLotRequest request,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        if (request.phase() == PhaseLot.CLOTURE) {
            throw ApiException.forbidden("Pour clôturer un lot, utilisez l'endpoint réservé au Propriétaire (/cloturer).");
        }

        Lot lot = lotRepository.findByIdAndFermeId(lotId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Lot introuvable dans cette ferme."));

        if (lot.getPhase() == PhaseLot.CLOTURE) {
            throw ApiException.conflict("Ce lot est déjà clôturé et ne peut plus changer de phase.");
        }

        PhaseLot anciennePhase = lot.getPhase();
        lot.setPhase(request.phase());
        lot = lotRepository.save(lot);

        auditService.enregistrer(
                lot.getFerme(),
                loadActor(currentUser),
                "LOT_PHASE_CHANGED",
                "Lot",
                lot.getId(),
                anciennePhase.name(),
                lot.getPhase().name(),
                ClientIpResolver.resolve(httpRequest)
        );

        return toLotResponse(lot, calculerOccupantsBatiment(lot.getBatiment().getId()));
    }

    @Transactional
    public LotResponse cloturerLot(
            Long fermeId,
            Long lotId,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        Lot lot = lotRepository.findByIdAndFermeId(lotId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Lot introuvable dans cette ferme."));

        if (lot.getPhase() == PhaseLot.CLOTURE) {
            throw ApiException.conflict("Ce lot est déjà clôturé.");
        }

        PhaseLot anciennePhase = lot.getPhase();
        lot.setPhase(PhaseLot.CLOTURE);
        lot.setDateCloture(LocalDate.now());
        lot = lotRepository.save(lot);

        // Libérer le bâtiment si aucun autre lot actif n'y est présent
        Batiment batiment = lot.getBatiment();
        if (!lotRepository.existsByBatimentIdAndPhaseNot(batiment.getId(), PhaseLot.CLOTURE)) {
            batiment.setStatut(StatutBatiment.LIBRE);
            batimentRepository.save(batiment);
        }

        auditService.enregistrer(
                lot.getFerme(),
                loadActor(currentUser),
                "LOT_CLOTURE",
                "Lot",
                lot.getId(),
                anciennePhase.name(),
                "CLOTURE (effectifFinal=" + lot.getEffectifPresent() + ")",
                ClientIpResolver.resolve(httpRequest)
        );

        return toLotResponse(lot, 0);
    }

    // =========================================================================
    // VÉRIFICATION AUTOMATIQUE DES ALERTES DE SÉPARATION / SURPEUPLEMENT
    // =========================================================================

    /**
     * Vérifie les lots actifs (d'une ferme donnée, ou de toute la plateforme si fermeId == null)
     * et crée des alertes idempotentes lorsqu'un bâtiment dépasse la capacité autorisée pour l'âge des poussins
     * (séparation en 2 dès 1 mois / 4-6 sem., puis limite adulte dès 2 mois / 8 sem.).
     */
    @Transactional
    public int verifierAlertesCapacite(Long fermeId) {
        List<Lot> actifs = (fermeId != null)
                ? lotRepository.findByFermeIdAndPhaseNot(fermeId, PhaseLot.CLOTURE)
                : lotRepository.findByPhaseNot(PhaseLot.CLOTURE);

        Map<Long, Integer> occParBatiment = new HashMap<>();
        for (Lot l : actifs) {
            occParBatiment.merge(l.getBatiment().getId(), l.getEffectifPresent(), Integer::sum);
        }

        int alertesCreees = 0;
        for (Lot lot : actifs) {
            if (!lot.getFerme().estActive()) {
                continue;
            }
            Batiment bat = lot.getBatiment();
            int ageActuel = calculerAgeActuel(lot.getDateArrivee(), lot.getAgeInitialSemaines(), null);
            int capAdulte = bat.getCapaciteMax();
            int capActuelle = calculerCapaciteAutorisee(capAdulte, ageActuel);
            int totalBat = occParBatiment.getOrDefault(bat.getId(), lot.getEffectifPresent());

            if (totalBat > capActuelle) {
                int surplus = totalBat - capActuelle;
                String titre;
                String message;
                if (ageActuel < 8) {
                    titre = "Séparation urgente (1 mois) : " + lot.getCodeLot() + " (" + bat.getCode() + ")";
                    message = "Le lot " + lot.getCodeLot() + " a " + ageActuel + " semaines avec "
                            + totalBat + " poussins dans " + bat.getNom()
                            + " (max autorisé entre 1 et 2 mois : " + capActuelle
                            + "). Séparez les poussins en 2 en transférant au moins "
                            + surplus + " poussins vers un autre bâtiment.";
                } else {
                    titre = "Capacité max dépassée (2 mois+) : " + lot.getCodeLot() + " (" + bat.getCode() + ")";
                    message = "Le lot " + lot.getCodeLot() + " a " + ageActuel + " semaines (2 mois et +) avec "
                            + totalBat + " sujets dans " + bat.getNom()
                            + ", au-dessus de la capacité maximale adulte (" + capAdulte
                            + "). Veuillez transférer au moins " + surplus + " sujets vers un autre bâtiment.";
                }

                if (!alerteRepository.existsByFermeIdAndTypeAndTitreAndLueFalse(
                        lot.getFerme().getId(), TypeAlerte.SURPEUPLEMENT_LOT, titre)) {
                    alerteRepository.save(Alerte.builder()
                            .ferme(lot.getFerme())
                            .type(TypeAlerte.SURPEUPLEMENT_LOT)
                            .titre(titre)
                            .message(message)
                            .severite(SeveriteAlerte.CRITICAL)
                            .lue(false)
                            .build());
                    alertesCreees++;
                }
            } else if (ageActuel >= 5 && ageActuel < 8 && totalBat > capAdulte) {
                // Rappel préventif entre 5 et 7 semaines avant l'échéance des 2 mois (8 sem.)
                int aTransferer = totalBat - capAdulte;
                String titre = "Préparer séparation (2 mois) : " + lot.getCodeLot() + " (" + bat.getCode() + ")";
                String message = "Le lot " + lot.getCodeLot() + " a " + ageActuel + " semaines ("
                        + totalBat + " poussins dans " + bat.getNom()
                        + "). Dès 8 semaines (2 mois), ce bâtiment ne devra pas dépasser "
                        + capAdulte + " sujets : prévoyez le transfert d'au moins "
                        + aTransferer + " sujets.";

                if (!alerteRepository.existsByFermeIdAndTypeAndTitreAndLueFalse(
                        lot.getFerme().getId(), TypeAlerte.SURPEUPLEMENT_LOT, titre)) {
                    alerteRepository.save(Alerte.builder()
                            .ferme(lot.getFerme())
                            .type(TypeAlerte.SURPEUPLEMENT_LOT)
                            .titre(titre)
                            .message(message)
                            .severite(SeveriteAlerte.WARNING)
                            .lue(false)
                            .build());
                    alertesCreees++;
                }
            }
        }
        return alertesCreees;
    }

    // =========================================================================
    // HELPERS PRIVÉS
    // =========================================================================

    private void verifierCapaciteBatimentPourAjout(Batiment batiment, int nouveauxSujets, int ageSemaines) {
        int capAdulte = batiment.getCapaciteMax();
        int capAutorisee = calculerCapaciteAutorisee(capAdulte, ageSemaines);

        List<Lot> lotsPresents = lotRepository.findByBatimentIdAndPhaseNot(batiment.getId(), PhaseLot.CLOTURE);
        int occupantsActuels = 0;
        for (Lot present : lotsPresents) {
            occupantsActuels += present.getEffectifPresent();
            int agePresent = calculerAgeActuel(present.getDateArrivee(), present.getAgeInitialSemaines(), null);
            capAutorisee = Math.min(capAutorisee, calculerCapaciteAutorisee(capAdulte, agePresent));
        }

        int totalApresAjout = occupantsActuels + nouveauxSujets;
        if (totalApresAjout > capAutorisee) {
            int placesRestantes = Math.max(0, capAutorisee - occupantsActuels);
            throw ApiException.badRequest(
                    "Capacité dépassée pour le bâtiment " + batiment.getCode() + " (" + batiment.getNom() + ") : "
                            + "à " + ageSemaines + " semaine(s) [" + libelleTrancheAge(ageSemaines) + "], "
                            + "la capacité maximale autorisée est de " + capAutorisee + " sujets "
                            + "(capacité adulte : " + capAdulte + "). "
                            + (occupantsActuels > 0
                                    ? "Il y a déjà " + occupantsActuels + " sujets présents (reste " + placesRestantes + " places)."
                                    : "Vous essayez d'enregistrer " + nouveauxSujets + " sujets.")
            );
        }
    }

    private int calculerOccupantsBatiment(Long batimentId) {
        return lotRepository.findByBatimentIdAndPhaseNot(batimentId, PhaseLot.CLOTURE)
                .stream()
                .mapToInt(Lot::getEffectifPresent)
                .sum();
    }

    private String resoudreCodeLotTransfert(Long fermeId, String codeSource, String demande) {
        if (demande != null && !demande.isBlank()) {
            String clean = demande.trim().toUpperCase();
            if (lotRepository.existsByFermeIdAndCodeLotIgnoreCase(fermeId, clean)) {
                throw ApiException.conflict("Un lot portant le code '" + clean + "' existe déjà dans cette ferme.");
            }
            return clean;
        }
        for (int i = 1; i <= 50; i++) {
            String candidate = codeSource + "-T" + i;
            if (!lotRepository.existsByFermeIdAndCodeLotIgnoreCase(fermeId, candidate)) {
                return candidate;
            }
        }
        return codeSource + "-" + System.currentTimeMillis() % 10000;
    }

    private int calculerAgeActuel(LocalDate dateArrivee, int ageInitialSemaines, LocalDate dateCloture) {
        LocalDate refDate = dateCloture != null ? dateCloture : LocalDate.now();
        long weeksElapsed = Math.max(0L, ChronoUnit.WEEKS.between(dateArrivee, refDate));
        return ageInitialSemaines + (int) weeksElapsed;
    }

    private Utilisateur loadActor(CustomUserDetails details) {
        return utilisateurRepository.findById(details.getId()).orElse(null);
    }

    private BatimentResponse toBatimentResponse(Batiment b) {
        return new BatimentResponse(
                b.getId(),
                b.getFerme().getId(),
                b.getCode(),
                b.getNom(),
                b.getCapaciteMax(),
                b.getStatut()
        );
    }

    private LotResponse toLotResponse(Lot l, int occupantsBatiment) {
        int ageActuel = calculerAgeActuel(l.getDateArrivee(), l.getAgeInitialSemaines(), l.getDateCloture());
        int capAdulte = l.getBatiment().getCapaciteMax();
        int capActuelle = calculerCapaciteAutorisee(capAdulte, ageActuel);

        boolean alerteCapacite = false;
        String messageCapacite = null;
        if (l.getPhase() != PhaseLot.CLOTURE) {
            if (occupantsBatiment > capActuelle) {
                alerteCapacite = true;
                int surplus = occupantsBatiment - capActuelle;
                messageCapacite = ageActuel < 8
                        ? "Séparation requise (1 mois+) : transférez au moins " + surplus + " poussins (max " + capActuelle + ")"
                        : "Capacité adulte dépassée (2 mois+) : transférez au moins " + surplus + " sujets (max " + capAdulte + ")";
            } else if (ageActuel >= 5 && ageActuel < 8 && occupantsBatiment > capAdulte) {
                alerteCapacite = true;
                messageCapacite = "À 8 sem. (2 mois), max " + capAdulte + " sujets — prévoyez de transférer "
                        + (occupantsBatiment - capAdulte) + " poussins";
            }
        }

        return new LotResponse(
                l.getId(),
                l.getFerme().getId(),
                l.getBatiment().getId(),
                l.getBatiment().getCode(),
                l.getBatiment().getNom(),
                capAdulte,
                capActuelle,
                alerteCapacite,
                messageCapacite,
                l.getSouche().getId(),
                l.getSouche().getNom(),
                l.getCodeLot(),
                l.getDateArrivee(),
                l.getEffectifInitial(),
                l.getEffectifPresent(),
                l.getAgeInitialSemaines(),
                ageActuel,
                l.getFournisseur(),
                l.getCoutAchat(),
                l.getPhase(),
                l.getDateCloture()
        );
    }
}
