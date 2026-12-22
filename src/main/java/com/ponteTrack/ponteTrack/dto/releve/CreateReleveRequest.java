package com.ponteTrack.ponteTrack.dto.releve;

import com.ponteTrack.ponteTrack.entity.enums.MotifMortalite;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record CreateReleveRequest(
        /**
         * UUID généré côté mobile pour garantir l'idempotence en mode Offline-First.
         * Si omis (saisie web en ligne), un UUID est généré automatiquement côté serveur.
         */
        @Size(max = 36)
        String clientUuid,

        @NotNull(message = "L'identifiant du lot est obligatoire.")
        Long lotId,

        @NotNull(message = "La date du relevé est obligatoire.")
        LocalDate dateReleve,

        @Min(value = 0, message = "Le nombre de morts ne peut pas être négatif.")
        Integer nbMorts,

        MotifMortalite motifMortalite,

        @Min(value = 0, message = "Le nombre de réformes ne peut pas être négatif.")
        Integer nbReformes,

        @DecimalMin(value = "0.00", message = "La quantité d'aliment ne peut pas être négative.")
        BigDecimal quantiteAlimentKg,

        @Size(max = 100)
        String typeAliment,

        @Min(value = 0, message = "Le nombre d'alvéoles commercialisables ne peut pas être négatif.")
        Integer alveolesCommercialisables,

        @Min(value = 0, message = "Le nombre d'œufs commercialisables ne peut pas être négatif.")
        Integer oeufsCommercialisables,

        @Min(value = 0, message = "Le nombre d'œufs fêlés/cassés ne peut pas être négatif.")
        Integer oeufsFelesCasses,

        @Min(value = 0, message = "Le nombre d'œufs sales ne peut pas être négatif.")
        Integer oeufsSales,

        @Min(value = 0, message = "Le nombre de petits œufs ne peut pas être négatif.")
        Integer oeufsPetits,

        @Size(max = 500)
        String commentaire,

        Instant dateSaisieLocale
) {
}
