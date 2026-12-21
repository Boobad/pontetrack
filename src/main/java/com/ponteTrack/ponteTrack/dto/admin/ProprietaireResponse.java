package com.ponteTrack.ponteTrack.dto.admin;

import com.ponteTrack.ponteTrack.dto.auth.FermeResumeDto;

import java.time.Instant;
import java.util.List;

public record ProprietaireResponse(
        Long id,
        String nom,
        String prenom,
        String email,
        String telephone,
        boolean actif,
        Instant dateCreation,
        List<FermeResumeDto> fermesAssignees
) {
}
