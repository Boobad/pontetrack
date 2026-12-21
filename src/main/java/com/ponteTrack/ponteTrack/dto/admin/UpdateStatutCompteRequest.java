package com.ponteTrack.ponteTrack.dto.admin;

import jakarta.validation.constraints.NotNull;

public record UpdateStatutCompteRequest(
        @NotNull(message = "Le champ actif (true/false) est obligatoire.")
        Boolean actif
) {
}
