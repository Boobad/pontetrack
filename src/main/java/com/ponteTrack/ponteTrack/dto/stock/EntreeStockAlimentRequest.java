package com.ponteTrack.ponteTrack.dto.stock;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record EntreeStockAlimentRequest(
        @NotNull(message = "La quantité achetée (kg) est obligatoire.")
        @DecimalMin(value = "0.01", message = "La quantité doit être supérieure à 0.")
        BigDecimal quantiteKg,

        @DecimalMin(value = "0.00", message = "Le prix unitaire ne peut pas être négatif.")
        BigDecimal prixUnitaireKg,

        @DecimalMin(value = "0.00", message = "Le coût total ne peut pas être négatif.")
        BigDecimal coutTotal,

        @Size(max = 255)
        String motif,

        /**
         * Si true (par défaut), enregistre automatiquement une ChargeExploitation de catégorie ALIMENT.
         */
        Boolean enregistrerCharge
) {
}
