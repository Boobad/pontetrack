package com.ponteTrack.ponteTrack.dto.audit;

import java.time.Instant;

public record JournalAuditResponse(
        Long id,
        Long fermeId,
        Long utilisateurId,
        String utilisateurEmail,
        String action,
        String entite,
        Long entiteId,
        String ancienneValeur,
        String nouvelleValeur,
        String ipAddress,
        Instant dateAction
) {
}
