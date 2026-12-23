package com.ponteTrack.ponteTrack.dto.vente;

import java.math.BigDecimal;
import java.util.List;

public record CreancesSummaryResponse(
        BigDecimal totalCreances,
        int nombreClientsDebiteurs,
        List<ClientResponse> clientsDebiteurs
) {
}
