package com.ponteTrack.ponteTrack.dto.releve;

import com.ponteTrack.ponteTrack.entity.enums.MotifMortalite;
import com.ponteTrack.ponteTrack.entity.enums.StatutSync;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record ReleveResponse(
        Long id,
        String clientUuid,
        Long fermeId,
        Long lotId,
        String codeLot,
        Long auteurId,
        String auteurNom,
        LocalDate dateReleve,
        Integer nbMorts,
        MotifMortalite motifMortalite,
        Integer nbReformes,
        Integer effectifPresentApresReleve,
        BigDecimal quantiteAlimentKg,
        String typeAliment,
        Integer oeufsCommercialisables,
        Integer oeufsFelesCasses,
        Integer oeufsSales,
        Integer oeufsPetits,
        Integer totalOeufsJour,
        BigDecimal tauxPontePct,
        BigDecimal tauxMortalitePct,
        BigDecimal consoParSujetG,
        String commentaire,
        StatutSync syncStatut,
        Instant dateSaisieLocale,
        Instant dateSynchronisation
) {
}
