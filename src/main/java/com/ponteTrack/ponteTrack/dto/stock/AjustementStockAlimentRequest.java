package com.ponteTrack.ponteTrack.dto.stock;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AjustementStockAlimentRequest(
        /**
         * Variation en kg (positive pour ajout d'inventaire, négative pour perte/démarque).
         */
        @NotNull(message = "La variation en kg est obligatoire.")
        BigDecimal variationKg,

        @NotBlank(message = "Le motif de l'ajustement est obligatoire (traçabilité audit).")
        @Size(max = 255)
        String motif
) {
}
