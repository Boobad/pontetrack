package com.ponteTrack.ponteTrack.dto.elevage;

import java.math.BigDecimal;
import java.util.List;

public record SoucheResponse(
        Long id,
        String nom,
        String description,
        List<NormePonteDto> normes
) {
    public record NormePonteDto(
            Integer semaineAge,
            BigDecimal tauxPonteNormePct,
            BigDecimal consoNormeG,
            BigDecimal mortaliteMaxPct
    ) {
    }
}
