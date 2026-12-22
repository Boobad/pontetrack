package com.ponteTrack.ponteTrack.dto.prophylaxie;

import com.ponteTrack.ponteTrack.entity.enums.StatutIntervention;
import com.ponteTrack.ponteTrack.entity.enums.TypeProphylaxie;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ProphylaxieResponse(
        Long id,
        Long fermeId,
        Long lotId,
        String codeLot,
        TypeProphylaxie type,
        String produit,
        String dosage,
        LocalDate datePrevue,
        LocalDate dateExecution,
        BigDecimal cout,
        String intervenant,
        StatutIntervention statut,
        String notes
) {
}
