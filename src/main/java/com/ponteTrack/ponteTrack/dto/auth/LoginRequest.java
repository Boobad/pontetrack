package com.ponteTrack.ponteTrack.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "L'adresse email est obligatoire.")
        @Email(message = "Format d'adresse email invalide.")
        @Size(max = 180)
        String email,

        @NotBlank(message = "Le mot de passe est obligatoire.")
        @Size(max = 128)
        String motDePasse
) {
}
