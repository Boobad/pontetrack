package com.ponteTrack.ponteTrack.dto.auth;

import com.ponteTrack.ponteTrack.entity.enums.StatutFerme;

public record FermeResumeDto(
        Long id,
        String nom,
        String localisation,
        StatutFerme statut
) {
}
