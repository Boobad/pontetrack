package com.ponteTrack.ponteTrack.dto.admin;

import com.ponteTrack.ponteTrack.entity.enums.StatutFerme;
import jakarta.validation.constraints.NotNull;

public record UpdateStatutFermeRequest(
        @NotNull(message = "Le statut de la ferme est obligatoire (ACTIF ou SUSPENDU).")
        StatutFerme statut
) {
}
