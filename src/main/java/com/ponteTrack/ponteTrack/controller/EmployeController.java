package com.ponteTrack.ponteTrack.controller;

import com.ponteTrack.ponteTrack.dto.admin.UpdateStatutCompteRequest;
import com.ponteTrack.ponteTrack.dto.audit.JournalAuditResponse;
import com.ponteTrack.ponteTrack.dto.employe.CreateEmployeRequest;
import com.ponteTrack.ponteTrack.dto.employe.EmployeResponse;
import com.ponteTrack.ponteTrack.dto.employe.UpdateEmployeRequest;
import com.ponteTrack.ponteTrack.security.CustomUserDetails;
import com.ponteTrack.ponteTrack.service.EmployeService;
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
 * Module 1 : Gestion de l'équipe de la ferme et journal d'audit (isolation stricte par fermeId).
 */
@RestController
@RequestMapping("/api/fermes/{fermeId}")
@RequiredArgsConstructor
public class EmployeController {

    private final EmployeService employeService;

    @PostMapping("/employes/creer")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'SUPER_ADMIN')")
    public ResponseEntity<EmployeResponse> createEmploye(
            @PathVariable Long fermeId,
            @Valid @RequestBody CreateEmployeRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(employeService.createEmploye(fermeId, request, currentUser, httpRequest));
    }

    @GetMapping("/employes/liste")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'SUPER_ADMIN')")
    public ResponseEntity<List<EmployeResponse>> listEmployes(@PathVariable Long fermeId) {
        return ResponseEntity.ok(employeService.listEmployes(fermeId));
    }

    @PutMapping("/employes/{employeId}/update")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'SUPER_ADMIN')")
    public ResponseEntity<EmployeResponse> updateEmploye(
            @PathVariable Long fermeId,
            @PathVariable Long employeId,
            @Valid @RequestBody UpdateEmployeRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(employeService.updateEmploye(fermeId, employeId, request, currentUser, httpRequest));
    }

    @PatchMapping("/employes/{employeId}/statut")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'SUPER_ADMIN')")
    public ResponseEntity<EmployeResponse> updateStatutEmploye(
            @PathVariable Long fermeId,
            @PathVariable Long employeId,
            @Valid @RequestBody UpdateStatutCompteRequest request,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(
                employeService.updateStatutEmploye(fermeId, employeId, request, currentUser, httpRequest)
        );
    }

    @GetMapping("/audit/liste")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'SUPER_ADMIN')")
    public ResponseEntity<Page<JournalAuditResponse>> getAuditFerme(
            @PathVariable Long fermeId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(employeService.getAuditFerme(fermeId, page, size));
    }
}
