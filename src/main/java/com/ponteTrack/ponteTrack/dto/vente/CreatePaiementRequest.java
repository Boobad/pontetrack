package com.ponteTrack.ponteTrack.dto.vente;

import com.ponteTrack.ponteTrack.entity.enums.ModePaiement;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreatePaiementRequest(
        @NotNull(message = "Le montant du paiement est obligatoire.")
        @DecimalMin(value = "0.01", message = "Le montant du paiement doit être supérieur à 0.")
        BigDecimal montant,

        @NotNull(message = "Le mode de paiement est obligatoire (ESPECES, MOBILE_MONEY, VIREMENT).")
        ModePaiement modePaiement,

        @Size(max = 120)
        String referenceTransaction
) {
}
