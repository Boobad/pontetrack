package com.ponteTrack.ponteTrack.dto.employe;

import com.ponteTrack.ponteTrack.entity.enums.Role;

import java.time.Instant;

public record EmployeResponse(
        Long id,
        String nom,
        String prenom,
        String email,
        String telephone,
        Role role,
        boolean actif,
        boolean affectationActive,
        Instant dateAffectation,
        Instant lastLoginAt
) {
}
