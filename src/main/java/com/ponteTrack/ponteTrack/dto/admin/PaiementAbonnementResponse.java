package com.ponteTrack.ponteTrack.dto.admin;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record PaiementAbonnementResponse(
        Long id,
        Long fermeId,
        String fermeNom,
        Integer nombreMois,
        BigDecimal montant,
        String modePaiement,
        String referenceTransaction,
        String note,
        LocalDate dateDebutPeriode,
        LocalDate dateFinPeriode,
        Instant datePaiement,
        String enregistreParEmail
) {
}
