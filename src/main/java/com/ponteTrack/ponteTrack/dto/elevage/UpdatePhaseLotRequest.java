package com.ponteTrack.ponteTrack.dto.elevage;

import com.ponteTrack.ponteTrack.entity.enums.PhaseLot;
import jakarta.validation.constraints.NotNull;

public record UpdatePhaseLotRequest(
        @NotNull(message = "La nouvelle phase est obligatoire (DEMARRAGE, ENTREE_PONTE, PIC_PONTE, REFORME).")
        PhaseLot phase
) {
}
