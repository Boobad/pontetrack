package com.ponteTrack.ponteTrack.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "Le mot de passe actuel est obligatoire.")
        @Size(max = 128)
        String motDePasseActuel,

        @NotBlank(message = "Le nouveau mot de passe est obligatoire.")
        @Size(min = 10, max = 128, message = "Le mot de passe doit contenir entre 10 et 128 caractères.")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z\\d]).{10,}$",
                message = "Le mot de passe doit contenir au moins une majuscule, une minuscule, un chiffre et un caractère spécial."
        )
        String nouveauMotDePasse
) {
}
