package com.ponteTrack.ponteTrack.dto.stock;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record UpdatePrixOeufRequest(
        @NotNull(message = "Le prix à l'unité est obligatoire.")
        @DecimalMin(value = "0.00", message = "Le prix à l'unité ne peut pas être négatif.")
        BigDecimal prixUnite,

        @NotNull(message = "Le prix par alvéole (30 œufs) est obligatoire.")
        @DecimalMin(value = "0.00", message = "Le prix par alvéole ne peut pas être négatif.")
        BigDecimal prixAlveole30,

        @NotNull(message = "Le prix par carton est obligatoire.")
        @DecimalMin(value = "0.00", message = "Le prix par carton ne peut pas être négatif.")
        BigDecimal prixCarton
) {
}
