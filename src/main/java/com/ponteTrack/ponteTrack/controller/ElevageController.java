package com.ponteTrack.ponteTrack.controller;

import com.ponteTrack.ponteTrack.dto.elevage.*;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import com.ponteTrack.ponteTrack.service.ElevageService;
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
 * Module 2 : Gestion des Souches, Bâtiments (poulaillers) et Lots.
 */
@RestController
@RequiredArgsConstructor
public class ElevageController {

    private final ElevageService elevageService;

    @GetMapping("/api/souches/liste")
    public ResponseEntity<List<SoucheResponse>> listSouches() {
        return ResponseEntity.ok(elevageService.listSouches());
    }

    @PostMapping("/api/fermes/{fermeId}/batiments/creer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'CHEF_ELEVAGE')")
    public ResponseEntity<BatimentResponse> createBatiment(
            @PathVariable Long fermeId,
            @Valid @RequestBody BatimentRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(elevageService.createBatiment(fermeId, request));
    }

    @GetMapping("/api/fermes/{fermeId}/batiments/liste")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<List<BatimentResponse>> listBatiments(@PathVariable Long fermeId) {
        return ResponseEntity.ok(elevageService.listBatiments(fermeId));
    }

    @PutMapping("/api/fermes/{fermeId}/batiments/{batimentId}/update")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'CHEF_ELEVAGE')")
    public ResponseEntity<BatimentResponse> updateBatiment(
            @PathVariable Long fermeId,
            @PathVariable Long batimentId,
            @Valid @RequestBody BatimentRequest request
    ) {
        return ResponseEntity.ok(elevageService.updateBatiment(fermeId, batimentId, request));
    }

    @PostMapping("/api/fermes/{fermeId}/lots/creer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'CHEF_ELEVAGE')")
    public ResponseEntity<LotResponse> createLot(
            @PathVariable Long fermeId,
            @Valid @RequestBody CreateLotRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(elevageService.createLot(fermeId, request, currentUser, httpRequest));
    }

    @GetMapping("/api/fermes/{fermeId}/lots/liste")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<List<LotResponse>> listLots(
            @PathVariable Long fermeId,
            @RequestParam(defaultValue = "false") boolean actifsSeulement
    ) {
        return ResponseEntity.ok(elevageService.listLots(fermeId, actifsSeulement));
    }

    @GetMapping("/api/fermes/{fermeId}/lots/{lotId}/detail")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<LotResponse> getLot(@PathVariable Long fermeId, @PathVariable Long lotId) {
        return ResponseEntity.ok(elevageService.getLot(fermeId, lotId));
    }

    @PatchMapping("/api/fermes/{fermeId}/lots/{lotId}/phase")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'CHEF_ELEVAGE')")
    public ResponseEntity<LotResponse> updatePhaseLot(
            @PathVariable Long fermeId,
            @PathVariable Long lotId,
            @Valid @RequestBody UpdatePhaseLotRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(elevageService.updatePhaseLot(fermeId, lotId, request, currentUser, httpRequest));
    }

    @PostMapping("/api/fermes/{fermeId}/lots/{lotId}/transferer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'CHEF_ELEVAGE')")
    public ResponseEntity<TransfertLotResponse> transfererLot(
            @PathVariable Long fermeId,
            @PathVariable Long lotId,
            @Valid @RequestBody TransfertLotRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(elevageService.transfererLot(fermeId, lotId, request, currentUser, httpRequest));
    }

    @PostMapping("/api/fermes/{fermeId}/lots/{lotId}/cloturer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE')")
    public ResponseEntity<LotResponse> cloturerLot(
            @PathVariable Long fermeId,
            @PathVariable Long lotId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(elevageService.cloturerLot(fermeId, lotId, currentUser, httpRequest));
    }
}
