package com.ponteTrack.ponteTrack.dto.prophylaxie;

import com.ponteTrack.ponteTrack.entity.enums.TypeProphylaxie;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateProphylaxieRequest(
        @NotNull(message = "L'identifiant du lot est obligatoire.")
        Long lotId,

        @NotNull(message = "Le type d'intervention est obligatoire (VACCIN, VERMIFUGE, ANTI_STRESS, TRAITEMENT).")
        TypeProphylaxie type,

        @NotBlank(message = "Le nom du produit est obligatoire.")
        @Size(max = 150)
        String produit,

        @Size(max = 120)
        String dosage,

        @NotNull(message = "La date prévue est obligatoire.")
        LocalDate datePrevue,

        @DecimalMin(value = "0.00", message = "Le coût ne peut pas être négatif.")
        BigDecimal cout,

        @Size(max = 150)
        String intervenant,

        @Size(max = 500)
        String notes
) {
}
