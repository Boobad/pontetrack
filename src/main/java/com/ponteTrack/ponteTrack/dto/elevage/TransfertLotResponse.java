package com.ponteTrack.ponteTrack.dto.elevage;

public record TransfertLotResponse(
        LotResponse lotSource,
        LotResponse lotDestination,
        int quantiteTransferee,
        boolean transfertTotal,
        String message
) {
}
