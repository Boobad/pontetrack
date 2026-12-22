package com.ponteTrack.ponteTrack.dto.prophylaxie;

import com.ponteTrack.ponteTrack.entity.enums.SeveriteAlerte;
import com.ponteTrack.ponteTrack.entity.enums.TypeAlerte;

import java.time.Instant;

public record AlerteResponse(
        Long id,
        Long fermeId,
        TypeAlerte type,
        String titre,
        String message,
        SeveriteAlerte severite,
        boolean lue,
        Instant dateCreation
) {
}
