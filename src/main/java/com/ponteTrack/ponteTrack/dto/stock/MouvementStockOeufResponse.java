package com.ponteTrack.ponteTrack.dto.stock;

import com.ponteTrack.ponteTrack.entity.enums.CategorieOeuf;
import com.ponteTrack.ponteTrack.entity.enums.TypeMouvementOeuf;

import java.time.Instant;

public record MouvementStockOeufResponse(
        Long id,
        Long stockOeufId,
        CategorieOeuf categorie,
        TypeMouvementOeuf type,
        Integer quantiteUnites,
        Long releveId,
        Long venteId,
        String auteurNom,
        String motif,
        Instant dateMouvement
) {
}
