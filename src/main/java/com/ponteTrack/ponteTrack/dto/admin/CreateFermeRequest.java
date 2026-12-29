package com.ponteTrack.ponteTrack.dto.admin;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreateFermeRequest(
        @NotBlank(message = "Le nom de la ferme est obligatoire.")
        @Size(min = 2, max = 150, message = "Le nom doit contenir entre 2 et 150 caractères.")
        String nom,

        @Size(max = 255, message = "La localisation ne doit pas dépasser 255 caractères.")
        String localisation,

        @Size(max = 30, message = "Le téléphone ne doit pas dépasser 30 caractères.")
        String telephone,

        @Min(value = 1, message = "Le nombre d'alvéoles par carton doit être au moins 1.")
        @Max(value = 50, message = "Le nombre d'alvéoles par carton ne peut pas dépasser 50.")
        Integer nbAlveolesParCarton,

        @DecimalMin(value = "0.00", message = "Le tarif mensuel ne peut pas être négatif.")
        BigDecimal montantMensuelAbonnement,

        @Min(value = 0, message = "Les jours d'essai gratuit ne peuvent pas être négatifs.")
        @Max(value = 90, message = "L'essai gratuit ne peut pas dépasser 90 jours.")
        Integer joursEssaiGratuit,

        @Min(value = 0, message = "Le nombre de mois payés ne peut pas être négatif.")
        @Max(value = 36, message = "Maximum 36 mois.")
        Integer moisInitiauxPayes,

        @Size(max = 40)
        String modePaiementInitial,

        @Size(max = 120)
        String referencePaiementInitial
) {
}
