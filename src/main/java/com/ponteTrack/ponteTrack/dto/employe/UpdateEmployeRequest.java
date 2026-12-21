package com.ponteTrack.ponteTrack.dto.employe;

import com.ponteTrack.ponteTrack.entity.enums.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateEmployeRequest(
        @NotBlank(message = "Le nom est obligatoire.")
        @Size(max = 100)
        String nom,

        @NotBlank(message = "Le prénom est obligatoire.")
        @Size(max = 100)
        String prenom,

        @Size(max = 30)
        String telephone,

        @NotNull(message = "Le rôle de l'employé est obligatoire.")
        Role role
) {
}
