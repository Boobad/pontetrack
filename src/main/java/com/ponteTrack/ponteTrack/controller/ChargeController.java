package com.ponteTrack.ponteTrack.controller;

import com.ponteTrack.ponteTrack.dto.finance.ChargeResponse;
import com.ponteTrack.ponteTrack.dto.finance.CreateChargeRequest;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import com.ponteTrack.ponteTrack.service.ChargeService;
import jakarta.servlet.http.HttpServletRequest;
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
import java.util.Map;

/**
 * Module 6 (Finances) : Charges d'exploitation (aliments, énergie, salaires, soins).
 */
@RestController
@RequestMapping("/api/fermes/{fermeId}/charges")
@RequiredArgsConstructor
public class ChargeController {

    private final ChargeService chargeService;

    @PostMapping("/creer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'CHEF_ELEVAGE')")
    public ResponseEntity<ChargeResponse> createCharge(
            @PathVariable Long fermeId,
            @Valid @RequestBody CreateChargeRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(chargeService.createCharge(fermeId, request, currentUser));
    }

    @GetMapping("/liste")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'CHEF_ELEVAGE')")
    public ResponseEntity<List<ChargeResponse>> listCharges(
            @PathVariable Long fermeId,
            @RequestParam(required = false) Long lotId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin
    ) {
        return ResponseEntity.ok(chargeService.listCharges(fermeId, lotId, debut, fin));
    }

    @DeleteMapping("/{chargeId}/supprimer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE')")
    public ResponseEntity<Map<String, String>> deleteCharge(
            @PathVariable Long fermeId,
            @PathVariable Long chargeId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        chargeService.deleteCharge(fermeId, chargeId, currentUser, httpRequest);
        return ResponseEntity.ok(Map.of("message", "Charge supprimée et tracée dans le journal d'audit."));
    }
}
