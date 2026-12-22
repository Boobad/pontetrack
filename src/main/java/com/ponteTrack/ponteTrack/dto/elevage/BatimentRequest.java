package com.ponteTrack.ponteTrack.dto.elevage;

import com.ponteTrack.ponteTrack.entity.enums.StatutBatiment;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BatimentRequest(
        @NotBlank(message = "Le code du bâtiment est obligatoire (ex: BAT-A).")
        @Size(max = 40)
        String code,

        @NotBlank(message = "Le nom du bâtiment est obligatoire.")
        @Size(max = 120)
        String nom,

        @NotNull(message = "La capacité maximale est obligatoire.")
        @Min(value = 1, message = "La capacité maximale doit être supérieure à 0.")
        Integer capaciteMax,

        StatutBatiment statut
) {
}
