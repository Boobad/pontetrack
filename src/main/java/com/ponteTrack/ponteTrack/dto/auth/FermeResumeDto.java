package com.ponteTrack.ponteTrack.dto.auth;

import com.ponteTrack.ponteTrack.entity.Ferme;
import com.ponteTrack.ponteTrack.entity.enums.StatutAbonnement;
import com.ponteTrack.ponteTrack.entity.enums.StatutFerme;

import java.math.BigDecimal;
import java.time.LocalDate;

public record FermeResumeDto(
        Long id,
        String nom,
        String localisation,
        StatutFerme statut,
        LocalDate dateFinAbonnement,
        StatutAbonnement statutAbonnement,
        long joursRestantsAbonnement,
        boolean enEssaiGratuit,
        BigDecimal montantMensuelAbonnement
) {
    public static FermeResumeDto from(Ferme f) {
        return new FermeResumeDto(
                f.getId(),
                f.getNom(),
                f.getLocalisation(),
                f.getStatut(),
                f.getDateFinAbonnement(),
                f.getStatutAbonnement(),
                f.getJoursRestantsAbonnement(),
                Boolean.TRUE.equals(f.getEnEssaiGratuit()),
                f.getMontantMensuelEffectif()
        );
    }
}
