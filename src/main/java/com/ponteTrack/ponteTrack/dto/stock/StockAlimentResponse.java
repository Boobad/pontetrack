package com.ponteTrack.ponteTrack.dto.stock;

import java.math.BigDecimal;

public record StockAlimentResponse(
        Long id,
        Long fermeId,
        String typeAliment,
        BigDecimal quantiteActuelleKg,
        BigDecimal seuilCritiqueKg,
        BigDecimal prixUnitaireKg,
        boolean estMatierePremiere,
        boolean stockCritique
) {
}
