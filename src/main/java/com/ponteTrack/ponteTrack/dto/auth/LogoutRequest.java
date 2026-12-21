package com.ponteTrack.ponteTrack.dto.auth;

import jakarta.validation.constraints.Size;

public record LogoutRequest(
        @Size(max = 512)
        String refreshToken
) {
}
