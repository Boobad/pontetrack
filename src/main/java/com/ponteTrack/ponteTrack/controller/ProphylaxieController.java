package com.ponteTrack.ponteTrack.controller;

import com.ponteTrack.ponteTrack.dto.prophylaxie.*;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import com.ponteTrack.ponteTrack.service.ProphylaxieService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Module 4 : Santé, Prophylaxie, Rappels automatiques J-2 / Jour J et Alertes de la ferme.
 */
@RestController
@RequestMapping("/api/fermes/{fermeId}")
@RequiredArgsConstructor
public class ProphylaxieController {

    private final ProphylaxieService prophylaxieService;

    @PostMapping("/prophylaxie/creer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'CHEF_ELEVAGE', 'PROPRIETAIRE', 'SUPER_ADMIN')")
    public ResponseEntity<ProphylaxieResponse> planifier(
            @PathVariable Long fermeId,
            @Valid @RequestBody CreateProphylaxieRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(prophylaxieService.planifier(fermeId, request));
    }

    @GetMapping("/prophylaxie/liste")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<List<ProphylaxieResponse>> listInterventions(
            @PathVariable Long fermeId,
            @RequestParam(required = false) Long lotId
    ) {
        return ResponseEntity.ok(prophylaxieService.listInterventions(fermeId, lotId));
    }

    @PutMapping("/prophylaxie/{interventionId}/executer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'CHEF_ELEVAGE', 'PROPRIETAIRE', 'SUPER_ADMIN')")
    public ResponseEntity<ProphylaxieResponse> executer(
            @PathVariable Long fermeId,
            @PathVariable Long interventionId,
            @Valid @RequestBody(required = false) ExecuterProphylaxieRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(prophylaxieService.executer(fermeId, interventionId, request, currentUser));
    }

    @PatchMapping("/prophylaxie/{interventionId}/annuler")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'CHEF_ELEVAGE', 'PROPRIETAIRE', 'SUPER_ADMIN')")
    public ResponseEntity<ProphylaxieResponse> annuler(
            @PathVariable Long fermeId,
            @PathVariable Long interventionId
    ) {
        return ResponseEntity.ok(prophylaxieService.annuler(fermeId, interventionId));
    }

    @PostMapping("/prophylaxie/verifier-rappels")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'CHEF_ELEVAGE', 'PROPRIETAIRE', 'SUPER_ADMIN')")
    public ResponseEntity<Map<String, Object>> verifierRappels(@PathVariable Long fermeId) {
        int nb = prophylaxieService.genererRappelsAutomatiques(fermeId);
        return ResponseEntity.ok(Map.of(
                "rappelsGeneres", nb,
                "message", nb + " rappel(s) sanitaire(s) généré(s) pour cette ferme."
        ));
    }

    @GetMapping("/alertes/liste")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<List<AlerteResponse>> listAlertes(
            @PathVariable Long fermeId,
            @RequestParam(defaultValue = "false") boolean nonLuesSeulement
    ) {
        return ResponseEntity.ok(prophylaxieService.listAlertes(fermeId, nonLuesSeulement));
    }

    @PatchMapping("/alertes/{alerteId}/lire")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<AlerteResponse> marquerLue(
            @PathVariable Long fermeId,
            @PathVariable Long alerteId
    ) {
        return ResponseEntity.ok(prophylaxieService.marquerAlerteLue(fermeId, alerteId));
    }

    @PatchMapping("/alertes/tout-lire")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<Map<String, Object>> marquerToutesLues(@PathVariable Long fermeId) {
        int count = prophylaxieService.marquerToutesAlertesLues(fermeId);
        return ResponseEntity.ok(Map.of("alertesLues", count));
    }
}
