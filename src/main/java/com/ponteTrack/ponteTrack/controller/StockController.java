package com.ponteTrack.ponteTrack.controller;

import com.ponteTrack.ponteTrack.dto.stock.*;
import com.ponteTrack.ponteTrack.entity.enums.CategorieOeuf;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import com.ponteTrack.ponteTrack.service.StockService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Module 5 : Gestion des Stocks d'Aliments et de Stocks d'Œufs (tarifs & ajustements audités).
 */
@RestController
@RequestMapping("/api/fermes/{fermeId}/stocks")
@RequiredArgsConstructor
public class StockController {

    private final StockService stockService;

    // -------------------------------------------------------------------------
    // STOCKS D'ALIMENTS
    // -------------------------------------------------------------------------

    @PostMapping("/aliments/creer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'CHEF_ELEVAGE', 'PROPRIETAIRE')")
    public ResponseEntity<StockAlimentResponse> createStockAliment(
            @PathVariable Long fermeId,
            @Valid @RequestBody CreateStockAlimentRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(stockService.createStockAliment(fermeId, request, currentUser));
    }

    @GetMapping("/aliments/liste")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<List<StockAlimentResponse>> listStocksAliments(@PathVariable Long fermeId) {
        return ResponseEntity.ok(stockService.listStocksAliments(fermeId));
    }

    @PostMapping("/aliments/{stockId}/entree")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'CHEF_ELEVAGE', 'PROPRIETAIRE')")
    public ResponseEntity<StockAlimentResponse> entreeStockAliment(
            @PathVariable Long fermeId,
            @PathVariable Long stockId,
            @Valid @RequestBody EntreeStockAlimentRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(stockService.entreeStockAliment(fermeId, stockId, request, currentUser));
    }

    @PostMapping("/aliments/{stockId}/ajuster")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'CHEF_ELEVAGE', 'PROPRIETAIRE')")
    public ResponseEntity<StockAlimentResponse> ajusterStockAliment(
            @PathVariable Long fermeId,
            @PathVariable Long stockId,
            @Valid @RequestBody AjustementStockAlimentRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                stockService.ajusterStockAliment(fermeId, stockId, request, currentUser, httpRequest)
        );
    }

    @PostMapping("/aliments/fabriquer-melange")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'CHEF_ELEVAGE')")
    public ResponseEntity<StockAlimentResponse> fabriquerMelange(
            @PathVariable Long fermeId,
            @Valid @RequestBody FabriquerMelangeRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                stockService.fabriquerMelange(fermeId, request, currentUser, httpRequest)
        );
    }

    @GetMapping("/aliments/{stockId}/mouvements/liste")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<List<MouvementStockAlimentResponse>> listMouvementsAliment(
            @PathVariable Long fermeId,
            @PathVariable Long stockId
    ) {
        return ResponseEntity.ok(stockService.listMouvementsAliment(fermeId, stockId));
    }

    // -------------------------------------------------------------------------
    // STOCKS D'OEUFS & PRIX
    // -------------------------------------------------------------------------

    @GetMapping("/oeufs/liste")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<List<StockOeufResponse>> listStocksOeufs(@PathVariable Long fermeId) {
        return ResponseEntity.ok(stockService.listStocksOeufs(fermeId));
    }

    @PutMapping("/oeufs/{categorie}/prix")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'CHEF_ELEVAGE')")
    public ResponseEntity<StockOeufResponse> updatePrixOeuf(
            @PathVariable Long fermeId,
            @PathVariable CategorieOeuf categorie,
            @Valid @RequestBody UpdatePrixOeufRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(stockService.updatePrixOeuf(fermeId, categorie, request, currentUser, httpRequest));
    }

    @PostMapping("/oeufs/{categorie}/ajuster-casse")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'CHEF_ELEVAGE', 'PROPRIETAIRE')")
    public ResponseEntity<StockOeufResponse> ajusterCasseOeufs(
            @PathVariable Long fermeId,
            @PathVariable CategorieOeuf categorie,
            @Valid @RequestBody AjustementStockOeufRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                stockService.ajusterCasseOeufs(fermeId, categorie, request, currentUser, httpRequest)
        );
    }

    @GetMapping("/oeufs/{categorie}/mouvements/liste")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<List<MouvementStockOeufResponse>> listMouvementsOeuf(
            @PathVariable Long fermeId,
            @PathVariable CategorieOeuf categorie
    ) {
        return ResponseEntity.ok(stockService.listMouvementsOeuf(fermeId, categorie));
    }
}
