package com.ponteTrack.ponteTrack.dto.admin;

public record PlatformStatsResponse(
        long totalFermes,
        long fermesActives,
        long fermesSuspendues,
        long totalProprietaires,
        long totalEmployes,
        long totalLots
) {
}
