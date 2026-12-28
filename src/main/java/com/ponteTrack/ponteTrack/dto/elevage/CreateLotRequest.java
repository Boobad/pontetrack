package com.ponteTrack.ponteTrack.dto.elevage;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateLotRequest(
        @NotNull(message = "L'identifiant du bâtiment est obligatoire.")
        Long batimentId,

        Long soucheId,

        @Size(max = 100, message = "Le type de poulet ne doit pas dépasser 100 caractères.")
        String typePoulet,

        @NotBlank(message = "Le code du lot est obligatoire (ex: LOT-2026-01).")
        @Size(max = 60)
        String codeLot,

        @NotNull(message = "La date d'arrivée est obligatoire.")
        LocalDate dateArrivee,

        @NotNull(message = "L'effectif initial est obligatoire.")
        @Min(value = 1, message = "L'effectif initial doit être supérieur à 0.")
        Integer effectifInitial,

        @Min(value = 0, message = "L'âge initial en semaines ne peut pas être négatif.")
        Integer ageInitialSemaines,

        @Min(value = 0, message = "L'âge initial en jours ne peut pas être négatif.")
        Integer ageInitialJours,

        @Size(max = 150)
        String fournisseur,

        @DecimalMin(value = "0.00", message = "Le coût d'achat ne peut pas être négatif.")
        BigDecimal coutAchat
) {
}
