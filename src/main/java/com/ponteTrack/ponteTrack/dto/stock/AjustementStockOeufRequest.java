package com.ponteTrack.ponteTrack.dto.stock;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AjustementStockOeufRequest(
        /**
         * Variation en unités d'œufs (négatif pour casse/perte, positif pour régularisation d'inventaire).
         */
        @NotNull(message = "La variation en unités est obligatoire.")
        Integer variationUnites,

        @NotBlank(message = "Le motif est obligatoire (traçabilité audit).")
        @Size(max = 255)
        String motif
) {
}
