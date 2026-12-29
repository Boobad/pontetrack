package com.ponteTrack.ponteTrack.dto.admin;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record RenouvelerAbonnementRequest(
        @NotNull(message = "Le nombre de mois est obligatoire.")
        @Min(value = 1, message = "La durée minimale est de 1 mois.")
        @Max(value = 36, message = "La durée maximale est de 36 mois.")
        Integer nombreMois,

        @DecimalMin(value = "0.00", message = "Le montant ne peut pas être négatif.")
        BigDecimal montant,

        @NotBlank(message = "Le mode de paiement est obligatoire (ex: WAVE, ORANGE_MONEY, MTN_MONEY, ESPECES, VIREMENT).")
        @Size(max = 40)
        String modePaiement,

        @Size(max = 120)
        String referenceTransaction,

        @Size(max = 300)
        String note,

        @DecimalMin(value = "0.00", message = "Le tarif mensuel ne peut pas être négatif.")
        BigDecimal nouveauTarifMensuel
) {
}
