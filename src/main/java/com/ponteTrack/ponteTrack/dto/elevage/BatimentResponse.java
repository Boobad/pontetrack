package com.ponteTrack.ponteTrack.dto.elevage;

import com.ponteTrack.ponteTrack.entity.enums.StatutBatiment;

public record BatimentResponse(
        Long id,
        Long fermeId,
        String code,
        String nom,
        Integer capaciteMax,
        StatutBatiment statut
) {
}
