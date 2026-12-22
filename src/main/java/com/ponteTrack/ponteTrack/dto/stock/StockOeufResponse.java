package com.ponteTrack.ponteTrack.dto.stock;

import com.ponteTrack.ponteTrack.entity.enums.CategorieOeuf;

import java.math.BigDecimal;

public record StockOeufResponse(
        Long id,
        Long fermeId,
        CategorieOeuf categorie,
        Integer quantiteUnites,
        Integer equivalentAlveoles30,
        Integer resteUnites,
        Integer equivalentCartons,
        BigDecimal prixUnite,
        BigDecimal prixAlveole30,
        BigDecimal prixCarton
) {
}
