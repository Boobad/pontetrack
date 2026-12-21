package com.ponteTrack.ponteTrack.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshTokenRequest(
        @NotBlank(message = "Le refresh token est obligatoire.")
        @Size(max = 512)
        String refreshToken
) {
}
