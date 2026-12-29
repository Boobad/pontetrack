package com.ponteTrack.ponteTrack.dto.admin;

import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;
import java.time.LocalDate;

public record UpdateTarifAbonnementRequest(
        @DecimalMin(value = "0.00", message = "Le tarif mensuel ne peut pas être négatif.")
        BigDecimal montantMensuelAbonnement,

        LocalDate dateFinAbonnement
) {
}
