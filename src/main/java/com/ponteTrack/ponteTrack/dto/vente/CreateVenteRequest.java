package com.ponteTrack.ponteTrack.dto.vente;

import com.ponteTrack.ponteTrack.entity.enums.CategorieOeuf;
import com.ponteTrack.ponteTrack.entity.enums.FormatVente;
import com.ponteTrack.ponteTrack.entity.enums.ModePaiement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CreateVenteRequest(
        @NotNull(message = "L'identifiant du client est obligatoire.")
        Long clientId,

        @NotEmpty(message = "Une vente doit contenir au moins une ligne.")
        List<@Valid LigneVenteRequest> lignes,

        @DecimalMin(value = "0.00", message = "La remise ne peut pas être négative.")
        BigDecimal remise,

        @DecimalMin(value = "0.00", message = "Le montant payé ne peut pas être négatif.")
        BigDecimal montantPayeInitial,

        ModePaiement modePaiement,

        @Size(max = 120)
        String referenceTransaction
) {
    public record LigneVenteRequest(
            @NotNull(message = "La catégorie d'œufs est obligatoire.")
            CategorieOeuf categorieOeuf,

            @NotNull(message = "Le format de vente est obligatoire (UNITE, ALVEOLE_30, CARTON).")
            FormatVente format,

            @NotNull(message = "La quantité est obligatoire.")
            @Min(value = 1, message = "La quantité doit être au moins 1.")
            Integer quantiteFormat,

            /**
             * Prix unitaire optionnel (pour ce format). Si omis, le tarif configuré dans StockOeuf est appliqué automatiquement.
             */
            @DecimalMin(value = "0.00", message = "Le prix unitaire ne peut pas être négatif.")
            BigDecimal prixUnitaire
    ) {
    }
}
