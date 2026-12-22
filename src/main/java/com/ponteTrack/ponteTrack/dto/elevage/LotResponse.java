package com.ponteTrack.ponteTrack.dto.elevage;

import com.ponteTrack.ponteTrack.entity.enums.PhaseLot;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LotResponse(
        Long id,
        Long fermeId,
        Long batimentId,
        String batimentCode,
        String batimentNom,
        Long soucheId,
        String soucheNom,
        String codeLot,
        LocalDate dateArrivee,
        Integer effectifInitial,
        Integer effectifPresent,
        Integer ageInitialSemaines,
        Integer ageActuelSemaines,
        String fournisseur,
        BigDecimal coutAchat,
        PhaseLot phase,
        LocalDate dateCloture
) {
}
