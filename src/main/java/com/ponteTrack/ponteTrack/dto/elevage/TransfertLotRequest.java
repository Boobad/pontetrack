package com.ponteTrack.ponteTrack.dto.elevage;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Requête de transfert (partiel ou total) de sujets d'un lot vers un autre bâtiment.
 * Permet par exemple de séparer des poussins à 1 mois (×4 -> ×2) ou à 2 mois (×2 -> ×1).
 */
public record TransfertLotRequest(
        @NotNull(message = "Le bâtiment de destination est obligatoire.")
        Long batimentDestinationId,

        @NotNull(message = "Le nombre de sujets à transférer est obligatoire.")
        @Min(value = 1, message = "La quantité à transférer doit être supérieure ou égale à 1.")
        Integer quantite,

        @Size(max = 60, message = "Le code du nouveau lot ne doit pas dépasser 60 caractères.")
        String nouveauCodeLot
) {
}
