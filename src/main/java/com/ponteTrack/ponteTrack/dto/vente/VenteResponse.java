package com.ponteTrack.ponteTrack.dto.vente;

import com.ponteTrack.ponteTrack.entity.enums.CategorieOeuf;
import com.ponteTrack.ponteTrack.entity.enums.FormatVente;
import com.ponteTrack.ponteTrack.entity.enums.StatutVente;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record VenteResponse(
        Long id,
        Long fermeId,
        String numeroFacture,
        Long clientId,
        String clientNom,
        Long commercialId,
        String commercialNom,
        Instant dateVente,
        BigDecimal montantBrut,
        BigDecimal remise,
        BigDecimal montantNet,
        BigDecimal montantPaye,
        BigDecimal resteAPayer,
        StatutVente statut,
        List<LigneVenteDto> lignes,
        List<PaiementResponse> paiements
) {
    public record LigneVenteDto(
            Long id,
            CategorieOeuf categorieOeuf,
            FormatVente format,
            Integer quantiteFormat,
            Integer equivalentUnites,
            BigDecimal prixUnitaire,
            BigDecimal sousTotal
    ) {
    }
}
