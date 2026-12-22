package com.ponteTrack.ponteTrack.service;

import com.ponteTrack.ponteTrack.dto.prophylaxie.*;
import com.ponteTrack.ponteTrack.entity.*;
import com.ponteTrack.ponteTrack.entity.enums.*;
import com.ponteTrack.ponteTrack.exception.ApiException;
import com.ponteTrack.ponteTrack.repository.*;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ProphylaxieService {

    private final InterventionProphylaxieRepository prophylaxieRepository;
    private final LotRepository lotRepository;
    private final AlerteRepository alerteRepository;
    private final ChargeExploitationRepository chargeRepository;
    private final UtilisateurRepository utilisateurRepository;

    @Transactional
    public ProphylaxieResponse planifier(Long fermeId, CreateProphylaxieRequest request) {
        Lot lot = lotRepository.findByIdAndFermeId(request.lotId(), fermeId)
                .orElseThrow(() -> ApiException.notFound("Lot introuvable dans cette ferme."));

        if (lot.getPhase() == PhaseLot.CLOTURE) {
            throw ApiException.conflict("Impossible de planifier une intervention sur un lot clôturé.");
        }

        InterventionProphylaxie intervention = InterventionProphylaxie.builder()
                .ferme(lot.getFerme())
                .lot(lot)
                .type(request.type())
                .produit(request.produit().trim())
                .dosage(request.dosage() != null ? request.dosage().trim() : null)
                .datePrevue(request.datePrevue())
                .cout(request.cout() != null ? request.cout() : BigDecimal.ZERO)
                .intervenant(request.intervenant() != null ? request.intervenant().trim() : null)
                .statut(StatutIntervention.PLANIFIE)
                .notes(request.notes() != null ? request.notes().trim() : null)
                .build();
        intervention = prophylaxieRepository.save(intervention);

        return toResponse(intervention);
    }

    @Transactional(readOnly = true)
    public List<ProphylaxieResponse> listInterventions(Long fermeId, Long lotId) {
        List<InterventionProphylaxie> list;
        if (lotId != null) {
            lotRepository.findByIdAndFermeId(lotId, fermeId)
                    .orElseThrow(() -> ApiException.notFound("Lot introuvable dans cette ferme."));
            list = prophylaxieRepository.findByLotIdAndFermeIdOrderByDatePrevueAsc(lotId, fermeId);
        } else {
            list = prophylaxieRepository.findByFermeIdOrderByDatePrevueAsc(fermeId);
        }
        return list.stream().map(this::toResponse).toList();
    }

    @Transactional
    public ProphylaxieResponse executer(
            Long fermeId,
            Long interventionId,
            ExecuterProphylaxieRequest request,
            CustomUserDetails currentUser
    ) {
        InterventionProphylaxie intervention = prophylaxieRepository.findByIdAndFermeId(interventionId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Intervention prophylactique introuvable dans cette ferme."));

        if (intervention.getStatut() == StatutIntervention.EXECUTE) {
            throw ApiException.conflict("Cette intervention est déjà marquée comme exécutée.");
        }
        if (intervention.getStatut() == StatutIntervention.ANNULE) {
            throw ApiException.conflict("Impossible d'exécuter une intervention annulée.");
        }

        LocalDate dateExec = (request != null && request.dateExecution() != null)
                ? request.dateExecution()
                : LocalDate.now();
        intervention.setDateExecution(dateExec);

        if (request != null) {
            if (request.dosage() != null && !request.dosage().isBlank()) {
                intervention.setDosage(request.dosage().trim());
            }
            if (request.cout() != null) {
                intervention.setCout(request.cout());
            }
            if (request.intervenant() != null && !request.intervenant().isBlank()) {
                intervention.setIntervenant(request.intervenant().trim());
            }
            if (request.notes() != null && !request.notes().isBlank()) {
                intervention.setNotes(request.notes().trim());
            }
        }
        intervention.setStatut(StatutIntervention.EXECUTE);
        intervention = prophylaxieRepository.save(intervention);

        // Imputation automatique du coût vétérinaire en ChargeExploitation liée au lot
        if (intervention.getCout() != null && intervention.getCout().compareTo(BigDecimal.ZERO) > 0) {
            Utilisateur auteur = utilisateurRepository.findById(currentUser.getId())
                    .orElseThrow(() -> ApiException.notFound("Utilisateur introuvable."));
            chargeRepository.save(ChargeExploitation.builder()
                    .ferme(intervention.getFerme())
                    .lot(intervention.getLot())
                    .auteur(auteur)
                    .categorie(CategorieCharge.SOINS_VETERINAIRES)
                    .libelle(intervention.getType().name() + " - " + intervention.getProduit()
                            + " (Lot " + intervention.getLot().getCodeLot() + ")")
                    .montant(intervention.getCout())
                    .dateDepense(dateExec)
                    .build());
        }

        return toResponse(intervention);
    }

    @Transactional
    public ProphylaxieResponse annuler(Long fermeId, Long interventionId) {
        InterventionProphylaxie intervention = prophylaxieRepository.findByIdAndFermeId(interventionId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Intervention prophylactique introuvable dans cette ferme."));

        if (intervention.getStatut() == StatutIntervention.EXECUTE) {
            throw ApiException.conflict("Impossible d'annuler une intervention déjà exécutée.");
        }
        intervention.setStatut(StatutIntervention.ANNULE);
        intervention = prophylaxieRepository.save(intervention);
        return toResponse(intervention);
    }

    /**
     * Génère les alertes de rappel J-2 et Jour J (utilisé par le Scheduler quotidien et par l'endpoint manuel).
     * Si fermeId == null, traite toutes les fermes de la plateforme.
     */
    @Transactional
    public int genererRappelsAutomatiques(Long fermeId) {
        LocalDate aujourdhui = LocalDate.now();
        LocalDate dansDeuxJours = aujourdhui.plusDays(2);

        List<InterventionProphylaxie> candidats = prophylaxieRepository.findByDatePrevueInAndStatutNotIn(
                List.of(aujourdhui, dansDeuxJours),
                List.of(StatutIntervention.EXECUTE, StatutIntervention.ANNULE)
        );

        int rappelsGeneres = 0;
        for (InterventionProphylaxie item : candidats) {
            if (fermeId != null && !item.getFerme().getId().equals(fermeId)) {
                continue;
            }
            if (!item.getFerme().estActive()) {
                continue;
            }

            if (item.getDatePrevue().equals(dansDeuxJours) && item.getStatut() == StatutIntervention.PLANIFIE) {
                alerteRepository.save(Alerte.builder()
                        .ferme(item.getFerme())
                        .type(TypeAlerte.RAPPEL_VACCIN)
                        .titre("Rappel J-2 : " + item.getType() + " (" + item.getProduit() + ")")
                        .message("Intervention prévue le " + item.getDatePrevue() + " sur le lot "
                                + item.getLot().getCodeLot() + " (dosage : "
                                + (item.getDosage() != null ? item.getDosage() : "N/A") + ").")
                        .severite(SeveriteAlerte.WARNING)
                        .lue(false)
                        .build());
                item.setStatut(StatutIntervention.RAPPEL_J2_ENVOYE);
                prophylaxieRepository.save(item);
                rappelsGeneres++;
            } else if (item.getDatePrevue().equals(aujourdhui)
                    && (item.getStatut() == StatutIntervention.PLANIFIE
                    || item.getStatut() == StatutIntervention.RAPPEL_J2_ENVOYE)) {
                alerteRepository.save(Alerte.builder()
                        .ferme(item.getFerme())
                        .type(TypeAlerte.RAPPEL_VACCIN)
                        .titre("Jour J : " + item.getType() + " (" + item.getProduit() + ")")
                        .message("Intervention sanitaire à exécuter AUJOURD'HUI sur le lot "
                                + item.getLot().getCodeLot() + " (intervenant : "
                                + (item.getIntervenant() != null ? item.getIntervenant() : "Non spécifié") + ").")
                        .severite(SeveriteAlerte.CRITICAL)
                        .lue(false)
                        .build());
                item.setStatut(StatutIntervention.RAPPEL_JJ_ENVOYE);
                prophylaxieRepository.save(item);
                rappelsGeneres++;
            }
        }
        return rappelsGeneres;
    }

    // =========================================================================
    // ALERTES DE LA FERME
    // =========================================================================

    @Transactional(readOnly = true)
    public List<AlerteResponse> listAlertes(Long fermeId, boolean nonLuesSeulement) {
        List<Alerte> alertes = nonLuesSeulement
                ? alerteRepository.findByFermeIdAndLueFalseOrderByDateCreationDesc(fermeId)
                : alerteRepository.findByFermeIdOrderByDateCreationDesc(fermeId);
        return alertes.stream().map(this::toAlerteResponse).toList();
    }

    @Transactional
    public AlerteResponse marquerAlerteLue(Long fermeId, Long alerteId) {
        Alerte alerte = alerteRepository.findByIdAndFermeId(alerteId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Alerte introuvable dans cette ferme."));
        alerte.setLue(true);
        alerte = alerteRepository.save(alerte);
        return toAlerteResponse(alerte);
    }

    @Transactional
    public int marquerToutesAlertesLues(Long fermeId) {
        List<Alerte> nonLues = alerteRepository.findByFermeIdAndLueFalseOrderByDateCreationDesc(fermeId);
        for (Alerte a : nonLues) {
            a.setLue(true);
        }
        alerteRepository.saveAll(nonLues);
        return nonLues.size();
    }

    private ProphylaxieResponse toResponse(InterventionProphylaxie i) {
        return new ProphylaxieResponse(
                i.getId(),
                i.getFerme().getId(),
                i.getLot().getId(),
                i.getLot().getCodeLot(),
                i.getType(),
                i.getProduit(),
                i.getDosage(),
                i.getDatePrevue(),
                i.getDateExecution(),
                i.getCout(),
                i.getIntervenant(),
                i.getStatut(),
                i.getNotes()
        );
    }

    private AlerteResponse toAlerteResponse(Alerte a) {
        return new AlerteResponse(
                a.getId(),
                a.getFerme().getId(),
                a.getType(),
                a.getTitre(),
                a.getMessage(),
                a.getSeverite(),
                Boolean.TRUE.equals(a.getLue()),
                a.getDateCreation()
        );
    }
}
