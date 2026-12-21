package com.ponteTrack.ponteTrack.dto.admin;

import com.ponteTrack.ponteTrack.entity.enums.StatutFerme;

import java.time.Instant;
import java.util.List;

public record FermeResponse(
        Long id,
        String nom,
        String localisation,
        String telephone,
        StatutFerme statut,
        Integer nbAlveolesParCarton,
        Instant dateCreation,
        List<UtilisateurResumeDto> proprietaires,
        long nombreEmployesActifs
) {
}
