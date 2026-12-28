package com.ponteTrack.ponteTrack.dto.finance;

import com.ponteTrack.ponteTrack.entity.enums.CategorieCharge;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ChargeResponse(
        Long id,
        Long fermeId,
        Long lotId,
        String codeLot,
        CategorieCharge categorie,
        String categoriePersonnalisee,
        String categorieLibelle,
        String libelle,
        BigDecimal montant,
        LocalDate dateDepense,
        String auteurNom
) {
}
