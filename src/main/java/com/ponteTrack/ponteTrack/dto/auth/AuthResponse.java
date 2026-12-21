package com.ponteTrack.ponteTrack.dto.auth;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInSeconds,
        UserProfileResponse utilisateur
) {
}
