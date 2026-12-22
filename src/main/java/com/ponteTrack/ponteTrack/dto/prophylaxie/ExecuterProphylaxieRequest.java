package com.ponteTrack.ponteTrack.dto.prophylaxie;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExecuterProphylaxieRequest(
        LocalDate dateExecution,

        @Size(max = 120)
        String dosage,

        @DecimalMin(value = "0.00", message = "Le coût ne peut pas être négatif.")
        BigDecimal cout,

        @Size(max = 150)
        String intervenant,

        @Size(max = 500)
        String notes
) {
}
