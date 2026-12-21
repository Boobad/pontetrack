package com.ponteTrack.ponteTrack.dto.auth;

import com.ponteTrack.ponteTrack.entity.enums.Role;

import java.util.List;

public record UserProfileResponse(
        Long id,
        String nom,
        String prenom,
        String email,
        String telephone,
        Role role,
        boolean actif,
        List<FermeResumeDto> fermes
) {
}
