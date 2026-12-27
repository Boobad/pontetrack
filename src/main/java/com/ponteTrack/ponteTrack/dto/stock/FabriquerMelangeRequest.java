package com.ponteTrack.ponteTrack.dto.stock;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Requête de fabrication d'un mélange d'aliment maison (réservée au Chef d'Élevage).
 * Déduit automatiquement les matières premières prises au stock et crédite un aliment prêt
 * existant (targetAlimentId) ou nouvellement nommé (nouveauNomAliment).
 */
public record FabriquerMelangeRequest(
        Long targetAlimentId,

        @Size(max = 100)
        String nouveauNomAliment,

        @DecimalMin(value = "0.00")
        BigDecimal seuilCritiqueKg,

        @Valid
        List<IngredientStockItem> ingredientsStock,

        @Valid
        List<IngredientSupplementaireItem> ingredientsSupplementaires
) {
    public record IngredientStockItem(
            @NotNull(message = "L'identifiant de la matière première est obligatoire.")
            Long alimentId,

            @NotNull(message = "La quantité (kg) est obligatoire.")
            @DecimalMin(value = "0.01", message = "La quantité doit être supérieure à 0.")
            BigDecimal quantiteKg
    ) {}

    public record IngredientSupplementaireItem(
            @NotBlank(message = "Le nom de l'ingrédient supplémentaire est obligatoire.")
            @Size(max = 100)
            String nom,

            @NotNull(message = "La quantité (kg) est obligatoire.")
            @DecimalMin(value = "0.01", message = "La quantité doit être supérieure à 0.")
            BigDecimal quantiteKg
    ) {}
}
