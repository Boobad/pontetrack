package com.ponteTrack.ponteTrack.dto.releve;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record SyncRelevesRequest(
        @NotEmpty(message = "La liste des relevés à synchroniser ne peut pas être vide.")
        @Size(max = 200, message = "Maximum 200 relevés par lot de synchronisation.")
        List<@Valid CreateReleveRequest> releves
) {
}
