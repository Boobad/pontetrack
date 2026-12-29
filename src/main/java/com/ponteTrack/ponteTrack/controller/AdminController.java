package com.ponteTrack.ponteTrack.controller;

import com.ponteTrack.ponteTrack.dto.admin.*;
import com.ponteTrack.ponteTrack.dto.audit.JournalAuditResponse;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import com.ponteTrack.ponteTrack.service.AdminFermeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Module 0 : Administration Plateforme (strictement réservé au SUPER_ADMIN).
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminController {

    private final AdminFermeService adminFermeService;

    @PostMapping("/fermes/creer")
    public ResponseEntity<FermeResponse> createFerme(
            @Valid @RequestBody CreateFermeRequest request,
            @AuthenticationPrincipal CustomUserDetails admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminFermeService.createFerme(request, admin, httpRequest));
    }

    @GetMapping("/fermes/liste")
    public ResponseEntity<List<FermeResponse>> listFermes() {
        return ResponseEntity.ok(adminFermeService.listFermes());
    }

    @GetMapping("/fermes/{fermeId}/detail")
    public ResponseEntity<FermeResponse> getFerme(@PathVariable Long fermeId) {
        return ResponseEntity.ok(adminFermeService.getFerme(fermeId));
    }

    @PutMapping("/fermes/{fermeId}/update")
    public ResponseEntity<FermeResponse> updateFerme(
            @PathVariable Long fermeId,
            @Valid @RequestBody CreateFermeRequest request,
            @AuthenticationPrincipal CustomUserDetails admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminFermeService.updateFerme(fermeId, request, admin, httpRequest));
    }

    @PatchMapping("/fermes/{fermeId}/statut")
    public ResponseEntity<FermeResponse> updateStatutFerme(
            @PathVariable Long fermeId,
            @Valid @RequestBody UpdateStatutFermeRequest request,
            @AuthenticationPrincipal CustomUserDetails admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminFermeService.updateStatutFerme(fermeId, request, admin, httpRequest));
    }

    @PostMapping("/proprietaires/creer")
    public ResponseEntity<ProprietaireResponse> createProprietaire(
            @Valid @RequestBody CreateProprietaireRequest request,
            @AuthenticationPrincipal CustomUserDetails admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminFermeService.createProprietaire(request, admin, httpRequest));
    }

    @GetMapping("/proprietaires/liste")
    public ResponseEntity<List<ProprietaireResponse>> listProprietaires() {
        return ResponseEntity.ok(adminFermeService.listProprietaires());
    }

    @PostMapping("/fermes/{fermeId}/proprietaires/{proprietaireId}/assigner")
    public ResponseEntity<FermeResponse> assignProprietaire(
            @PathVariable Long fermeId,
            @PathVariable Long proprietaireId,
            @AuthenticationPrincipal CustomUserDetails admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                adminFermeService.assignProprietaireToFerme(fermeId, proprietaireId, admin, httpRequest)
        );
    }

    @DeleteMapping("/fermes/{fermeId}/proprietaires/{proprietaireId}/retirer")
    public ResponseEntity<FermeResponse> unassignProprietaire(
            @PathVariable Long fermeId,
            @PathVariable Long proprietaireId,
            @AuthenticationPrincipal CustomUserDetails admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                adminFermeService.unassignProprietaireFromFerme(fermeId, proprietaireId, admin, httpRequest)
        );
    }

    @PatchMapping("/utilisateurs/{userId}/statut")
    public ResponseEntity<UtilisateurResumeDto> updateCompteStatut(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateStatutCompteRequest request,
            @AuthenticationPrincipal CustomUserDetails admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminFermeService.updateCompteStatut(userId, request, admin, httpRequest));
    }

    @GetMapping("/stats")
    public ResponseEntity<PlatformStatsResponse> getPlatformStats() {
        return ResponseEntity.ok(adminFermeService.getPlatformStats());
    }

    @GetMapping("/audit/liste")
    public ResponseEntity<Page<JournalAuditResponse>> getGlobalAudit(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        return ResponseEntity.ok(adminFermeService.getGlobalAudit(page, size));
    }

    @PostMapping("/fermes/{fermeId}/abonnement/renouveler")
    public ResponseEntity<FermeResponse> renouvelerAbonnement(
            @PathVariable Long fermeId,
            @Valid @RequestBody RenouvelerAbonnementRequest request,
            @AuthenticationPrincipal CustomUserDetails admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminFermeService.renouvelerAbonnement(fermeId, request, admin, httpRequest));
    }

    @PatchMapping("/fermes/{fermeId}/abonnement/tarif")
    public ResponseEntity<FermeResponse> updateTarifAbonnement(
            @PathVariable Long fermeId,
            @Valid @RequestBody UpdateTarifAbonnementRequest request,
            @AuthenticationPrincipal CustomUserDetails admin,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(adminFermeService.updateTarifAbonnement(fermeId, request, admin, httpRequest));
    }

    @GetMapping("/abonnements/paiements/liste")
    public ResponseEntity<List<PaiementAbonnementResponse>> listPaiementsAbonnement(
            @RequestParam(required = false) Long fermeId
    ) {
        return ResponseEntity.ok(adminFermeService.listPaiementsAbonnement(fermeId));
    }

    @PostMapping("/abonnements/verifier-expirations")
    public ResponseEntity<java.util.Map<String, Object>> verifierExpirations() {
        int suspendues = adminFermeService.verifierAbonnementsExpires();
        return ResponseEntity.ok(java.util.Map.of(
                "fermesSuspendues", suspendues,
                "message", suspendues > 0
                        ? suspendues + " ferme(s) expirée(s) suspendue(s) automatiquement."
                        : "Aucune ferme supplémentaire à suspendre."
        ));
    }
}
