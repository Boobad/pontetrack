package com.ponteTrack.ponteTrack.controller;

import com.ponteTrack.ponteTrack.dto.dashboard.CourbePonteLotResponse;
import com.ponteTrack.ponteTrack.dto.dashboard.DashboardResumeResponse;
import com.ponteTrack.ponteTrack.service.DashboardService;
import com.ponteTrack.ponteTrack.service.RapportExportService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/**
 * Module 7 : Tableaux de Bord KPIs, Courbe de Ponte Réelle vs Norme Souche, et Exports PDF / Excel.
 */
@RestController
@RequestMapping("/api/fermes/{fermeId}")
@RequiredArgsConstructor
public class DashboardController {

    private static final MediaType EXCEL_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    );

    private final DashboardService dashboardService;
    private final RapportExportService rapportExportService;

    @GetMapping("/dashboard/resume")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<DashboardResumeResponse> getResume(@PathVariable Long fermeId) {
        return ResponseEntity.ok(dashboardService.getResumeFerme(fermeId));
    }

    @GetMapping("/dashboard/lots/{lotId}/courbe-ponte")
    @PreAuthorize("@tenantSecurity.canAccessFerme(#fermeId)")
    public ResponseEntity<CourbePonteLotResponse> getCourbePonteLot(
            @PathVariable Long fermeId,
            @PathVariable Long lotId
    ) {
        return ResponseEntity.ok(dashboardService.getCourbePonteLot(fermeId, lotId));
    }

    @GetMapping(value = "/rapports/elevage/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'CHEF_ELEVAGE')")
    public ResponseEntity<byte[]> exportElevagePdf(
            @PathVariable Long fermeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin
    ) {
        byte[] pdf = rapportExportService.exportElevagePdf(fermeId, debut, fin);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment().filename("rapport-elevage-ferme-" + fermeId + ".pdf").build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    @GetMapping("/rapports/elevage/excel")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'CHEF_ELEVAGE')")
    public ResponseEntity<byte[]> exportElevageExcel(
            @PathVariable Long fermeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin
    ) {
        byte[] xlsx = rapportExportService.exportElevageExcel(fermeId, debut, fin);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(EXCEL_MEDIA_TYPE);
        headers.setContentDisposition(ContentDisposition.attachment().filename("rapport-elevage-ferme-" + fermeId + ".xlsx").build());
        return ResponseEntity.ok().headers(headers).body(xlsx);
    }

    @GetMapping(value = "/rapports/ventes/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'COMMERCIAL')")
    public ResponseEntity<byte[]> exportVentesPdf(
            @PathVariable Long fermeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin
    ) {
        byte[] pdf = rapportExportService.exportVentesPdf(fermeId, debut, fin);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment().filename("rapport-ventes-ferme-" + fermeId + ".pdf").build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    @GetMapping("/rapports/ventes/excel")
    @PreAuthorize("@tenantSecurity.hasFermeRole(#fermeId, 'PROPRIETAIRE', 'COMMERCIAL')")
    public ResponseEntity<byte[]> exportVentesExcel(
            @PathVariable Long fermeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate debut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fin
    ) {
        byte[] xlsx = rapportExportService.exportVentesExcel(fermeId, debut, fin);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(EXCEL_MEDIA_TYPE);
        headers.setContentDisposition(ContentDisposition.attachment().filename("rapport-ventes-ferme-" + fermeId + ".xlsx").build());
        return ResponseEntity.ok().headers(headers).body(xlsx);
    }
}
