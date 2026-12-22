package com.ponteTrack.ponteTrack.controller;

import com.ponteTrack.ponteTrack.dto.releve.CreateReleveRequest;
import com.ponteTrack.ponteTrack.dto.releve.ReleveResponse;
import com.ponteTrack.ponteTrack.dto.releve.SyncRelevesRequest;
import com.ponteTrack.ponteTrack.dto.releve.SyncRelevesResponse;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import com.ponteTrack.ponteTrack.service.ReleveQuotidienService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Module 3 : Relevés Quotidiens, Synchronisation Offline-First et Calculs Zootechniques Automatiques.
 */
@RestController
@RequestMapping("/api/fermes/{fermeId}")
@RequiredArgsConstructor
public class ReleveQuotidienController {

    private final ReleveQuotidienService releveQuotidienService;

    @PostMapping("/releves/creer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'AGENT_TERRAIN', 'CHEF_ELEVAGE', 'PROPRIETAIRE', 'SUPER_ADMIN')")
    public ResponseEntity<ReleveResponse> createReleve(
            @PathVariable Long fermeId,
            @Valid @RequestBody CreateReleveRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(releveQuotidienService.createReleve(fermeId, request, currentUser));
    }

    @PostMapping("/releves/sync")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'AGENT_TERRAIN', 'CHEF_ELEVAGE', 'PROPRIETAIRE', 'SUPER_ADMIN')")
    public ResponseEntity<SyncRelevesResponse> syncReleves(
            @PathVariable Long fermeId,
            @Valid @RequestBody SyncRelevesRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.ok(releveQuotidienService.syncBatch(fermeId, request, currentUser));
    }

    @GetMapping("/lots/{lotId}/releves/liste")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<List<ReleveResponse>> listByLot(
            @PathVariable Long fermeId,
            @PathVariable Long lotId
    ) {
        return ResponseEntity.ok(releveQuotidienService.listByLot(fermeId, lotId));
    }

    @GetMapping("/releves/liste")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<List<ReleveResponse>> listByPeriode(
            @PathVariable Long fermeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin
    ) {
        return ResponseEntity.ok(releveQuotidienService.listByPeriode(fermeId, debut, fin));
    }
}
