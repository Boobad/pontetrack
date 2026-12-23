package com.ponteTrack.ponteTrack.dto.vente;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AnnulerVenteRequest(
        @NotBlank(message = "Le motif d'annulation est obligatoire (traçabilité audit).")
        @Size(max = 255)
        String motif
) {
}
