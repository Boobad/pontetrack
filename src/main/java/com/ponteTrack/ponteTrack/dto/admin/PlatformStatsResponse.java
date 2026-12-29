package com.ponteTrack.ponteTrack.dto.admin;

import java.math.BigDecimal;

public record PlatformStatsResponse(
        long totalFermes,
        long fermesActives,
        long fermesSuspendues,
        long totalProprietaires,
        long totalEmployes,
        long totalLots,
        long abonnementsExpirantBientot,
        long abonnementsEnGraceOuExpires,
        BigDecimal revenusAbonnementsMois,
        BigDecimal revenusAbonnementsTotal
) {
}
