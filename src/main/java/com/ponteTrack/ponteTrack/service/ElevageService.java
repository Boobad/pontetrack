package com.ponteTrack.ponteTrack.service;

import com.ponteTrack.ponteTrack.dto.elevage.*;
import com.ponteTrack.ponteTrack.entity.*;
import com.ponteTrack.ponteTrack.entity.enums.PhaseLot;
import com.ponteTrack.ponteTrack.entity.enums.StatutBatiment;
import com.ponteTrack.ponteTrack.exception.ApiException;
import com.ponteTrack.ponteTrack.repository.*;
import com.ponteTrack.ponteTrack.security.ClientIpResolver;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ElevageService {

    private final FermeRepository fermeRepository;
    private final BatimentRepository batimentRepository;
    private final SoucheRepository soucheRepository;
    private final NormePonteRepository normePonteRepository;
    private final LotRepository lotRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final AuditService auditService;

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
    // LOTS & CYCLE DE VIE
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
            throw ApiException.conflict("Impossible de créer un lot dans un bâtiment en maintenance.");
        }

        if (request.effectifInitial() > batiment.getCapaciteMax()) {
            throw ApiException.badRequest(
                    "L'effectif initial (" + request.effectifInitial()
                            + ") dépasse la capacité maximale du bâtiment (" + batiment.getCapaciteMax() + ")."
            );
        }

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
                .ageInitialSemaines(request.ageInitialSemaines())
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
                "codeLot=" + lot.getCodeLot() + ", effectif=" + lot.getEffectifInitial() + ", souche=" + souche.getNom(),
                ClientIpResolver.resolve(httpRequest)
        );

        return toLotResponse(lot);
    }

    @Transactional(readOnly = true)
    public List<LotResponse> listLots(Long fermeId, boolean actifsSeulement) {
        List<Lot> lots = actifsSeulement
                ? lotRepository.findByFermeIdAndPhaseNot(fermeId, PhaseLot.CLOTURE)
                : lotRepository.findByFermeIdOrderByDateArriveeDesc(fermeId);
        return lots.stream().map(this::toLotResponse).toList();
    }

    @Transactional(readOnly = true)
    public LotResponse getLot(Long fermeId, Long lotId) {
        Lot lot = lotRepository.findByIdAndFermeId(lotId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Lot introuvable dans cette ferme."));
        return toLotResponse(lot);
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

        return toLotResponse(lot);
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

        return toLotResponse(lot);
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

    private LotResponse toLotResponse(Lot l) {
        LocalDate refDate = l.getDateCloture() != null ? l.getDateCloture() : LocalDate.now();
        long weeksElapsed = Math.max(0L, ChronoUnit.WEEKS.between(l.getDateArrivee(), refDate));
        int ageActuel = l.getAgeInitialSemaines() + (int) weeksElapsed;

        return new LotResponse(
                l.getId(),
                l.getFerme().getId(),
                l.getBatiment().getId(),
                l.getBatiment().getCode(),
                l.getBatiment().getNom(),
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
