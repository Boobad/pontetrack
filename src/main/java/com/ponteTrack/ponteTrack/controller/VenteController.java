package com.ponteTrack.ponteTrack.controller;

import com.ponteTrack.ponteTrack.dto.admin.UpdateStatutCompteRequest;
import com.ponteTrack.ponteTrack.dto.vente.*;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import com.ponteTrack.ponteTrack.service.VenteService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Module 6 : Gestion Clientèle, Ventes multi-formats, Encaissements, Créances et Factures PDF.
 */
@RestController
@RequestMapping("/api/fermes/{fermeId}")
@RequiredArgsConstructor
public class VenteController {

    private final VenteService venteService;

    // -------------------------------------------------------------------------
    // CLIENTS
    // -------------------------------------------------------------------------

    @PostMapping("/clients/creer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'COMMERCIAL', 'PROPRIETAIRE')")
    public ResponseEntity<ClientResponse> createClient(
            @PathVariable Long fermeId,
            @Valid @RequestBody ClientRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(venteService.createClient(fermeId, request));
    }

    @GetMapping("/clients/liste")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'COMMERCIAL', 'PROPRIETAIRE')")
    public ResponseEntity<List<ClientResponse>> listClients(
            @PathVariable Long fermeId,
            @RequestParam(defaultValue = "false") boolean inclureArchives
    ) {
        return ResponseEntity.ok(venteService.listClients(fermeId, inclureArchives));
    }

    @PutMapping("/clients/{clientId}/update")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'COMMERCIAL', 'PROPRIETAIRE')")
    public ResponseEntity<ClientResponse> updateClient(
            @PathVariable Long fermeId,
            @PathVariable Long clientId,
            @Valid @RequestBody ClientRequest request
    ) {
        return ResponseEntity.ok(venteService.updateClient(fermeId, clientId, request));
    }

    @PatchMapping("/clients/{clientId}/statut")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'COMMERCIAL', 'PROPRIETAIRE')")
    public ResponseEntity<ClientResponse> updateStatutClient(
            @PathVariable Long fermeId,
            @PathVariable Long clientId,
            @Valid @RequestBody UpdateStatutCompteRequest request
    ) {
        return ResponseEntity.ok(venteService.updateStatutClient(fermeId, clientId, request));
    }

    // -------------------------------------------------------------------------
    // VENTES & FACTURES PDF
    // -------------------------------------------------------------------------

    @PostMapping("/ventes/creer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'COMMERCIAL', 'PROPRIETAIRE')")
    public ResponseEntity<VenteResponse> createVente(
            @PathVariable Long fermeId,
            @Valid @RequestBody CreateVenteRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(venteService.createVente(fermeId, request, currentUser));
    }

    @GetMapping("/ventes/liste")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'COMMERCIAL', 'PROPRIETAIRE')")
    public ResponseEntity<List<VenteResponse>> listVentes(
            @PathVariable Long fermeId,
            @RequestParam(required = false) Long clientId
    ) {
        return ResponseEntity.ok(venteService.listVentes(fermeId, clientId));
    }

    @GetMapping("/ventes/{venteId}/detail")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'COMMERCIAL', 'PROPRIETAIRE')")
    public ResponseEntity<VenteResponse> getVente(
            @PathVariable Long fermeId,
            @PathVariable Long venteId
    ) {
        return ResponseEntity.ok(venteService.getVente(fermeId, venteId));
    }

    @PostMapping("/ventes/{venteId}/annuler")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'COMMERCIAL', 'PROPRIETAIRE')")
    public ResponseEntity<VenteResponse> annulerVente(
            @PathVariable Long fermeId,
            @PathVariable Long venteId,
            @Valid @RequestBody AnnulerVenteRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(venteService.annulerVente(fermeId, venteId, request, currentUser, httpRequest));
    }

    @GetMapping(value = "/ventes/{venteId}/facture-pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'COMMERCIAL', 'PROPRIETAIRE')")
    public ResponseEntity<byte[]> downloadFacturePdf(
            @PathVariable Long fermeId,
            @PathVariable Long venteId
    ) {
        byte[] pdf = venteService.genererFacturePdf(fermeId, venteId);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.inline().filename("facture-vente-" + venteId + ".pdf").build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    // -------------------------------------------------------------------------
    // ENCAISSEMENTS & CREANCES
    // -------------------------------------------------------------------------

    @PostMapping("/ventes/{venteId}/paiements/creer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'COMMERCIAL', 'PROPRIETAIRE')")
    public ResponseEntity<PaiementResponse> enregistrerPaiement(
            @PathVariable Long fermeId,
            @PathVariable Long venteId,
            @Valid @RequestBody CreatePaiementRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(venteService.enregistrerPaiement(fermeId, venteId, request, currentUser));
    }

    @GetMapping("/ventes/{venteId}/paiements/liste")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'COMMERCIAL', 'PROPRIETAIRE')")
    public ResponseEntity<List<PaiementResponse>> listPaiementsVente(
            @PathVariable Long fermeId,
            @PathVariable Long venteId
    ) {
        return ResponseEntity.ok(venteService.listPaiementsVente(fermeId, venteId));
    }

    @GetMapping("/creances/liste")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'COMMERCIAL', 'PROPRIETAIRE')")
    public ResponseEntity<CreancesSummaryResponse> getCreances(@PathVariable Long fermeId) {
        return ResponseEntity.ok(venteService.getCreances(fermeId));
    }
}
