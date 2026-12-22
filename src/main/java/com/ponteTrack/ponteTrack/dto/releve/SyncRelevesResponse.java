package com.ponteTrack.ponteTrack.dto.releve;

import java.util.List;

public record SyncRelevesResponse(
        int totalRecus,
        int synchronises,
        int dejaExistants,
        int erreurs,
        List<SyncItemResult> resultats
) {
    public record SyncItemResult(
            String clientUuid,
            String statut,
            String message,
            ReleveResponse releve
    ) {
    }
}
