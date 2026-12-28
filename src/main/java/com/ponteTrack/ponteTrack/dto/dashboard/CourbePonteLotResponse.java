package com.ponteTrack.ponteTrack.dto.dashboard;

import com.ponteTrack.ponteTrack.entity.enums.PhaseLot;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CourbePonteLotResponse(
        Long lotId,
        String codeLot,
        String soucheNom,
        PhaseLot phase,
        Integer effectifInitial,
        Integer effectifPresent,
        BigDecimal mortaliteCumuleePct,
        long totalOeufsProduits,
        BigDecimal coutAchatLot,
        BigDecimal totalChargesLot,
        BigDecimal coutTotalLot,
        BigDecimal coutRevientParOeuf,
        List<PointCourbeSemaine> points,
        List<PointCourbeJour> pointsJours
) {
    public record PointCourbeSemaine(
            Integer semaineAge,
            BigDecimal tauxPonteReelPct,
            BigDecimal tauxPonteNormePct,
            BigDecimal ecartPontePct,
            BigDecimal consoReelleG,
            BigDecimal consoNormeG,
            long totalOeufsSemaine,
            int totalMortsSemaine
    ) {
    }

    public record PointCourbeJour(
            LocalDate dateReleve,
            Integer semaineAge,
            BigDecimal tauxPonteReelPct,
            BigDecimal tauxPonteNormePct,
            long totalOeufsJour,
            int totalMortsJour
    ) {
    }
}
