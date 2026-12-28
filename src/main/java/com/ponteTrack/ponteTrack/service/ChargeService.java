package com.ponteTrack.ponteTrack.service;

import com.ponteTrack.ponteTrack.dto.finance.ChargeResponse;
import com.ponteTrack.ponteTrack.dto.finance.CreateChargeRequest;
import com.ponteTrack.ponteTrack.entity.ChargeExploitation;
import com.ponteTrack.ponteTrack.entity.Ferme;
import com.ponteTrack.ponteTrack.entity.Lot;
import com.ponteTrack.ponteTrack.entity.Utilisateur;
import com.ponteTrack.ponteTrack.entity.enums.CategorieCharge;
import com.ponteTrack.ponteTrack.exception.ApiException;
import com.ponteTrack.ponteTrack.repository.ChargeExploitationRepository;
import com.ponteTrack.ponteTrack.repository.FermeRepository;
import com.ponteTrack.ponteTrack.repository.LotRepository;
import com.ponteTrack.ponteTrack.repository.UtilisateurRepository;
import com.ponteTrack.ponteTrack.security.ClientIpResolver;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ChargeService {

    private final ChargeExploitationRepository chargeRepository;
    private final FermeRepository fermeRepository;
    private final LotRepository lotRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final AuditService auditService;

    @Transactional
    public ChargeResponse createCharge(Long fermeId, CreateChargeRequest request, CustomUserDetails currentUser) {
        Ferme ferme = fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));

        Lot lot = null;
        if (request.lotId() != null) {
            lot = lotRepository.findByIdAndFermeId(request.lotId(), fermeId)
                    .orElseThrow(() -> ApiException.notFound("Lot introuvable dans cette ferme."));
        }

        Utilisateur auteur = utilisateurRepository.findById(currentUser.getId())
                .orElseThrow(() -> ApiException.notFound("Utilisateur introuvable."));

        String catPerso = (request.categoriePersonnalisee() != null && !request.categoriePersonnalisee().isBlank())
                ? request.categoriePersonnalisee().trim()
                : null;
        CategorieCharge catEnum = request.categorie() != null ? request.categorie() : CategorieCharge.AUTRE;
        if (request.categorie() == null && catPerso == null) {
            throw ApiException.badRequest("Veuillez choisir ou saisir une catégorie de dépense.");
        }

        ChargeExploitation charge = ChargeExploitation.builder()
                .ferme(ferme)
                .lot(lot)
                .auteur(auteur)
                .categorie(catEnum)
                .categoriePersonnalisee(catPerso)
                .libelle(request.libelle().trim())
                .montant(request.montant())
                .dateDepense(request.dateDepense() != null ? request.dateDepense() : LocalDate.now())
                .build();
        charge = chargeRepository.save(charge);

        return toResponse(charge);
    }

    @Transactional(readOnly = true)
    public List<ChargeResponse> listCharges(Long fermeId, Long lotId, LocalDate debut, LocalDate fin) {
        List<ChargeExploitation> list;
        if (lotId != null) {
            lotRepository.findByIdAndFermeId(lotId, fermeId)
                    .orElseThrow(() -> ApiException.notFound("Lot introuvable dans cette ferme."));
            list = chargeRepository.findByFermeIdAndLotIdOrderByDateDepenseDesc(fermeId, lotId);
        } else if (debut != null || fin != null) {
            LocalDate d = debut != null ? debut : LocalDate.now().minusMonths(1);
            LocalDate f = fin != null ? fin : LocalDate.now();
            list = chargeRepository.findByFermeIdAndDateDepenseBetweenOrderByDateDepenseDesc(fermeId, d, f);
        } else {
            list = chargeRepository.findByFermeIdOrderByDateDepenseDesc(fermeId);
        }
        return list.stream().map(this::toResponse).toList();
    }

    @Transactional
    public void deleteCharge(
            Long fermeId,
            Long chargeId,
            CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        ChargeExploitation charge = chargeRepository.findByIdAndFermeId(chargeId, fermeId)
                .orElseThrow(() -> ApiException.notFound("Charge d'exploitation introuvable dans cette ferme."));

        Utilisateur auteur = utilisateurRepository.findById(currentUser.getId()).orElse(null);
        String oldVal = charge.getCategorieLibelle() + " | " + charge.getLibelle() + " | " + charge.getMontant();

        auditService.enregistrer(
                charge.getFerme(),
                auteur,
                "CHARGE_SUPPRIMEE",
                "ChargeExploitation",
                charge.getId(),
                oldVal,
                null,
                ClientIpResolver.resolve(httpRequest)
        );

        chargeRepository.delete(charge);
    }

    private ChargeResponse toResponse(ChargeExploitation c) {
        return new ChargeResponse(
                c.getId(),
                c.getFerme().getId(),
                c.getLot() != null ? c.getLot().getId() : null,
                c.getLot() != null ? c.getLot().getCodeLot() : null,
                c.getCategorie(),
                c.getCategoriePersonnalisee(),
                c.getCategorieLibelle(),
                c.getLibelle(),
                c.getMontant(),
                c.getDateDepense(),
                c.getAuteur().getPrenom() + " " + c.getAuteur().getNom()
        );
    }
}
