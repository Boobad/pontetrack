package com.ponteTrack.ponteTrack.dto.vente;

import com.ponteTrack.ponteTrack.entity.enums.TypeClient;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ClientRequest(
        @NotBlank(message = "Le nom du client est obligatoire.")
        @Size(max = 150)
        String nom,

        @Size(max = 30)
        String telephone,

        @Size(max = 255)
        String adresse,

        @NotNull(message = "Le type de client est obligatoire (GROSSISTE, REVENDEUR, PARTICULIER).")
        TypeClient typeClient
) {
}
