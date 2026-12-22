package com.ponteTrack.ponteTrack.dto.stock;

import com.ponteTrack.ponteTrack.entity.enums.TypeMouvementAliment;

import java.math.BigDecimal;
import java.time.Instant;

public record MouvementStockAlimentResponse(
        Long id,
        Long stockAlimentId,
        String typeAliment,
        TypeMouvementAliment type,
        BigDecimal quantiteKg,
        BigDecimal coutTotal,
        Long releveId,
        String auteurNom,
        String motif,
        Instant dateMouvement
) {
}
