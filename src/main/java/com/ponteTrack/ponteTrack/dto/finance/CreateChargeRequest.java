package com.ponteTrack.ponteTrack.dto.finance;

import com.ponteTrack.ponteTrack.entity.enums.CategorieCharge;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateChargeRequest(
        Long lotId,

        CategorieCharge categorie,

        @Size(max = 80, message = "Le nom de la catégorie ne doit pas dépasser 80 caractères.")
        String categoriePersonnalisee,

        @NotBlank(message = "Le libellé de la dépense est obligatoire.")
        @Size(max = 200)
        String libelle,

        @NotNull(message = "Le montant est obligatoire.")
        @DecimalMin(value = "0.01", message = "Le montant doit être supérieur à 0.")
        BigDecimal montant,

        LocalDate dateDepense
) {
}
