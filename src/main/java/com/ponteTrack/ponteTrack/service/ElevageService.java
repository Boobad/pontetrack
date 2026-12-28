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
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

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

    // Évite de relancer la vérification d'alertes à chaque GET /lots/liste (10 min de cache par ferme)
    private final Map<Long, Instant> lastCapacityCheckByFerme = new ConcurrentHashMap<>();
    private static final long CAPACITY_CHECK_COOLDOWN_SECONDS = 600L;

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
            return "moins d'1 mois";
        }
        if (ageSemaines < 8) {
            return "entre 1 et 2 mois";
        }
        return "2 mois et plus";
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

        if (request.ageInitialSemaines() == null && request.ageInitialJours() == null) {
            throw ApiException.badRequest("Veuillez renseigner l'âge initial du lot (en jours ou en semaines).");
        }
        int semSaisies = request.ageInitialSemaines() != null ? request.ageInitialSemaines() : 0;
        int joursSaisis = request.ageInitialJours() != null ? request.ageInitialJours() : 0;
        int totalJoursInitiaux = (semSaisies * 7) + joursSaisis;
        int ageInitialSemaines = totalJoursInitiaux / 7;

        int ageActuelJoursEstime = calculerAgeActuelJours(request.dateArrivee(), totalJoursInitiaux, null);
        int ageActuelEstime = ageActuelJoursEstime / 7;
        verifierCapaciteBatimentPourAjout(batiment, request.effectifInitial(), ageActuelEstime);

        Souche souche;
        if (request.typePoulet() != null && !request.typePoulet().isBlank()) {
            String nomType = request.typePoulet().trim();
            souche = soucheRepository.findByNomIgnoreCase(nomType)
                    .orElseGet(() -> soucheRepository.save(
                            Souche.builder()
                                    .nom(nomType)
                                    .description("Type de poulet ajouté par l'utilisateur")
                                    .build()
                    ));
        } else if (request.soucheId() != null) {
            souche = soucheRepository.findById(request.soucheId())
                    .orElseThrow(() -> ApiException.notFound("Type de poulet introuvable."));
        } else {
            throw ApiException.badRequest("Veuillez saisir le type de poulet.");
        }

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
                .ageInitialSemaines(ageInitialSemaines)
                .ageInitialJours(totalJoursInitiaux)
                .fournisseur(request.fournisseur() != null ? request.fournisseur().trim() : null)
                .coutAchat(request.coutAchat() != null ? request.coutAchat() : BigDecimal.ZERO)
                .phase(PhaseLot.DEMARRAGE)
                .build();
        lot = lotRepository.save(lot);

        batiment.setStatut(StatutBatiment.OCCUPE);
        batimentRepository.save(batiment);
        lastCapacityCheckByFerme.remove(fermeId);

        String ageAudit = totalJoursInitiaux < 7
                ? totalJoursInitiaux + "j"
                : (ageInitialSemaines + "sem" + (totalJoursInitiaux % 7 > 0 ? " " + (totalJoursInitiaux % 7) + "j" : ""));

        auditService.enregistrer(
                ferme,
                loadActor(currentUser),
                "LOT_CREATED",
                "Lot",
                lot.getId(),
                null,
                "codeLot=" + lot.getCodeLot() + ", effectif=" + lot.getEffectifInitial()
                        + ", ageInit=" + ageAudit + ", souche=" + souche.getNom(),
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

        int ageActuel = calculerAgeActuelJours(lotSource.getDateArrivee(), lotSource.getAgeInitialJoursEffectif(), null) / 7;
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
                    .ageInitialJours(lotSource.getAgeInitialJoursEffectif())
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
        lastCapacityCheckByFerme.remove(fermeId);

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
        // Génère automatiquement les alertes de séparation (au plus 1 fois toutes les 10 min par ferme)
        Instant now = Instant.now();
        Instant lastCheck = lastCapacityCheckByFerme.get(fermeId);
        if (lastCheck == null || ChronoUnit.SECONDS.between(lastCheck, now) >= CAPACITY_CHECK_COOLDOWN_SECONDS) {
            verifierAlertesCapacite(fermeId);
            lastCapacityCheckByFerme.put(fermeId, now);
        }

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
            int ageActuel = calculerAgeActuelJours(lot.getDateArrivee(), lot.getAgeInitialJoursEffectif(), null) / 7;
            int capAdulte = bat.getCapaciteMax();
            int capActuelle = calculerCapaciteAutorisee(capAdulte, ageActuel);
            int totalBat = occParBatiment.getOrDefault(bat.getId(), lot.getEffectifPresent());

            if (totalBat > capActuelle) {
                int surplus = totalBat - capActuelle;
                String titre;
                String message;
                if (ageActuel < 8) {
                    titre = "Séparer les poussins : " + lot.getCodeLot() + " (" + bat.getCode() + ")";
                    message = "Les poussins de " + bat.getNom() + " ont maintenant " + ageActuel
                            + " semaines. Ce poulailler est trop plein : transférez au moins "
                            + surplus + " poussins vers un autre poulailler.";
                } else {
                    titre = "Poulailler trop plein : " + lot.getCodeLot() + " (" + bat.getCode() + ")";
                    message = "Les poules de " + bat.getNom() + " ont dépassé 2 mois. "
                            + "Ce poulailler peut garder au maximum " + capAdulte
                            + " poules : transférez au moins " + surplus + " poules vers un autre poulailler.";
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
                String titre = "Bientôt séparer : " + lot.getCodeLot() + " (" + bat.getCode() + ")";
                String message = "Les poussins de " + bat.getNom() + " approchent les 2 mois. "
                        + "Prévoyez bientôt de transférer au moins " + aTransferer
                        + " poussins vers un autre poulailler (maximum " + capAdulte + " poules adultes).";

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
            int agePresent = calculerAgeActuelJours(present.getDateArrivee(), present.getAgeInitialJoursEffectif(), null) / 7;
            capAutorisee = Math.min(capAutorisee, calculerCapaciteAutorisee(capAdulte, agePresent));
        }

        int totalApresAjout = occupantsActuels + nouveauxSujets;
        if (totalApresAjout > capAutorisee) {
            int placesRestantes = Math.max(0, capAutorisee - occupantsActuels);
            String animal = ageSemaines < 8 ? "poussins" : "poules";
            throw ApiException.badRequest(
                    occupantsActuels > 0
                            ? "Trop de " + animal + " pour " + batiment.getNom()
                                    + " : il reste seulement " + placesRestantes
                                    + " places disponibles à cet âge. Réduisez le nombre ou choisissez un autre poulailler."
                            : "Trop de " + animal + " pour " + batiment.getNom()
                                    + " : à cet âge, ce poulailler peut accueillir au maximum " + capAutorisee
                                    + " " + animal + ". Réduisez le nombre ou utilisez un autre poulailler."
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

    private int calculerAgeActuelJours(LocalDate dateArrivee, int ageInitialJours, LocalDate dateCloture) {
        LocalDate refDate = dateCloture != null ? dateCloture : LocalDate.now();
        long daysElapsed = Math.max(0L, ChronoUnit.DAYS.between(dateArrivee, refDate));
        return ageInitialJours + (int) daysElapsed;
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
        int ageInitialJours = l.getAgeInitialJoursEffectif();
        int ageActuelJours = calculerAgeActuelJours(l.getDateArrivee(), ageInitialJours, l.getDateCloture());
        int ageActuel = ageActuelJours / 7;
        int capAdulte = l.getBatiment().getCapaciteMax();
        int capActuelle = calculerCapaciteAutorisee(capAdulte, ageActuel);

        boolean alerteCapacite = false;
        String messageCapacite = null;
        if (l.getPhase() != PhaseLot.CLOTURE) {
            if (occupantsBatiment > capActuelle) {
                alerteCapacite = true;
                int surplus = occupantsBatiment - capActuelle;
                messageCapacite = ageActuel < 8
                        ? "Poulailler trop plein : transférez au moins " + surplus + " poussins dans un autre poulailler."
                        : "Poulailler trop plein : transférez au moins " + surplus + " poules dans un autre poulailler.";
            } else if (ageActuel >= 5 && ageActuel < 8 && occupantsBatiment > capAdulte) {
                alerteCapacite = true;
                messageCapacite = "Bientôt 2 mois : prévoyez de transférer "
                        + (occupantsBatiment - capAdulte) + " poussins dans un autre poulailler.";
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
                ageInitialJours,
                ageActuelJours,
                l.getFournisseur(),
                l.getCoutAchat(),
                l.getPhase(),
                l.getDateCloture()
        );
    }
}
