package com.ponteTrack.ponteTrack.dto.vente;

import com.ponteTrack.ponteTrack.entity.enums.ModePaiement;

import java.math.BigDecimal;
import java.time.Instant;

public record PaiementResponse(
        Long id,
        Long venteId,
        String numeroFacture,
        BigDecimal montant,
        ModePaiement modePaiement,
        String referenceTransaction,
        String enregistreParNom,
        Instant datePaiement
) {
}
