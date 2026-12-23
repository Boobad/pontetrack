package com.ponteTrack.ponteTrack.dto.vente;

import com.ponteTrack.ponteTrack.entity.enums.TypeClient;

import java.math.BigDecimal;
import java.time.Instant;

public record ClientResponse(
        Long id,
        Long fermeId,
        String nom,
        String telephone,
        String adresse,
        TypeClient typeClient,
        BigDecimal encoursCredit,
        boolean actif,
        Instant dateCreation
) {
}
