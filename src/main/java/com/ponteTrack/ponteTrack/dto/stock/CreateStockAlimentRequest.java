package com.ponteTrack.ponteTrack.dto.stock;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateStockAlimentRequest(
        @NotBlank(message = "Le type d'aliment est obligatoire (ex: Pondeuse Phase 1).")
        @Size(max = 100)
        String typeAliment,

        @DecimalMin(value = "0.00", message = "La quantité initiale ne peut pas être négative.")
        BigDecimal quantiteInitialeKg,

        @NotNull(message = "Le seuil critique (kg) est obligatoire.")
        @DecimalMin(value = "0.00", message = "Le seuil critique ne peut pas être négatif.")
        BigDecimal seuilCritiqueKg,

        @DecimalMin(value = "0.00", message = "Le prix unitaire au kg ne peut pas être négatif.")
        BigDecimal prixUnitaireKg,

        Boolean estMatierePremiere
) {
}
