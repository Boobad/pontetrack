package com.ponteTrack.ponteTrack.dto.admin;

import com.ponteTrack.ponteTrack.entity.enums.Role;

public record UtilisateurResumeDto(
        Long id,
        String nom,
        String prenom,
        String email,
        String telephone,
        Role role,
        boolean actif
) {
}
