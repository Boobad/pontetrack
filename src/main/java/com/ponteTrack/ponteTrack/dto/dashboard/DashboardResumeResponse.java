package com.ponteTrack.ponteTrack.dto.dashboard;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DashboardResumeResponse(
        Long fermeId,
        String fermeNom,
        LocalDate dateReference,
        int nombreLotsActifs,
        int effectifTotalActif,
        BigDecimal tauxPonteMoyenPct,
        BigDecimal tauxMortaliteMoyen7jPct,
        BigDecimal consoMoyenneParSujetG,
        int stockOeufsCommercialisablesUnites,
        int stockOeufsCommercialisablesAlveoles,
        long stocksAlimentsCritiquesCount,
        long alertesNonLuesCount,
        BigDecimal chiffreAffairesMois,
        BigDecimal encaissementsMois,
        BigDecimal totalCreancesClients,
        BigDecimal chargesMois,
        BigDecimal margeNetteMois
) {
}
