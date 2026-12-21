package com.ponteTrack.ponteTrack.dto.employe;

import com.ponteTrack.ponteTrack.entity.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateEmployeRequest(
        @NotBlank(message = "Le nom est obligatoire.")
        @Size(max = 100)
        String nom,

        @NotBlank(message = "Le prénom est obligatoire.")
        @Size(max = 100)
        String prenom,

        @NotBlank(message = "L'email est obligatoire.")
        @Email(message = "Format d'email invalide.")
        @Size(max = 180)
        String email,

        @Size(max = 30)
        String telephone,

        @NotBlank(message = "Le mot de passe initial est obligatoire.")
        @Size(min = 10, max = 128, message = "Le mot de passe doit contenir entre 10 et 128 caractères.")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z\\d]).{10,}$",
                message = "Le mot de passe doit contenir au moins une majuscule, une minuscule, un chiffre et un caractère spécial."
        )
        String motDePasse,

        @NotNull(message = "Le rôle de l'employé est obligatoire (CHEF_ELEVAGE, AGENT_TERRAIN ou COMMERCIAL).")
        Role role
) {
}
