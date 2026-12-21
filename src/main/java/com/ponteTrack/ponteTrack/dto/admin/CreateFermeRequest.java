package com.ponteTrack.ponteTrack.dto.admin;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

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
        Integer nbAlveolesParCarton
) {
}
