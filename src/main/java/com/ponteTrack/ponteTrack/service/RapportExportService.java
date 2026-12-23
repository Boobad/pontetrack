package com.ponteTrack.ponteTrack.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.ponteTrack.ponteTrack.entity.*;
import com.ponteTrack.ponteTrack.entity.enums.StatutVente;
import com.ponteTrack.ponteTrack.exception.ApiException;
import com.ponteTrack.ponteTrack.repository.*;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RapportExportService {

    private static final Color VERT_PONTETRACK = new Color(27, 94, 32);
    private static final Color VERT_CLAIR = new Color(232, 245, 233);
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    private final FermeRepository fermeRepository;
    private final LotRepository lotRepository;
    private final ReleveQuotidienRepository releveRepository;
    private final VenteRepository venteRepository;
    private final ChargeExploitationRepository chargeRepository;
    private final ClientRepository clientRepository;

    // =========================================================================
    // RAPPORT D'ELEVAGE : PDF & EXCEL
    // =========================================================================

    @Transactional(readOnly = true)
    public byte[] exportElevagePdf(Long fermeId, LocalDate debut, LocalDate fin) {
        Ferme ferme = loadFerme(fermeId);
        LocalDate d = debut != null ? debut : LocalDate.now().minusDays(30);
        LocalDate f = fin != null ? fin : LocalDate.now();

        List<Lot> lots = lotRepository.findByFermeIdOrderByDateArriveeDesc(fermeId);
        List<ReleveQuotidien> releves = releveRepository
                .findByFermeIdAndDateReleveBetweenOrderByDateReleveAsc(fermeId, d, f);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 28, 28, 28, 28);
            PdfWriter.getInstance(doc, out);
            doc.open();

            addPdfBanner(doc, "PonteTrack — Rapport d'Élevage", ferme.getNom() + " | Période : " + d + " au " + f);

            // Section 1 : Lots
            doc.add(new Paragraph("1. État des Lots", sectionFont()));
            doc.add(new Paragraph(" "));
            PdfPTable lotTable = new PdfPTable(7);
            lotTable.setWidthPercentage(100);
            addPdfHeaders(lotTable, "Code Lot", "Bâtiment", "Souche", "Arrivée", "Eff. Init.", "Eff. Présent", "Phase");
            for (Lot l : lots) {
                addPdfRow(lotTable,
                        l.getCodeLot(),
                        l.getBatiment().getCode(),
                        l.getSouche().getNom(),
                        l.getDateArrivee().toString(),
                        String.valueOf(l.getEffectifInitial()),
                        String.valueOf(l.getEffectifPresent()),
                        l.getPhase().name()
                );
            }
            doc.add(lotTable);
            doc.add(new Paragraph(" "));

            // Section 2 : Relevés quotidiens
            doc.add(new Paragraph("2. Relevés Quotidiens (" + releves.size() + " saisies)", sectionFont()));
            doc.add(new Paragraph(" "));
            PdfPTable relTable = new PdfPTable(9);
            relTable.setWidthPercentage(100);
            addPdfHeaders(relTable, "Date", "Lot", "Morts", "Réf.", "Alim (kg)", "Œufs Comm.", "TP (%)", "TM (%)", "Conso (g/j)");
            for (ReleveQuotidien r : releves) {
                addPdfRow(relTable,
                        r.getDateReleve().toString(),
                        r.getLot().getCodeLot(),
                        String.valueOf(r.getNbMorts()),
                        String.valueOf(r.getNbReformes()),
                        r.getQuantiteAlimentKg().toPlainString(),
                        String.valueOf(r.getOeufsCommercialisables()),
                        r.getTauxPontePct() != null ? r.getTauxPontePct().toPlainString() : "0",
                        r.getTauxMortalitePct() != null ? r.getTauxMortalitePct().toPlainString() : "0",
                        r.getConsoParSujetG() != null ? r.getConsoParSujetG().toPlainString() : "0"
                );
            }
            doc.add(relTable);

            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Erreur lors de l'export PDF élevage.", ex);
        }
    }

    @Transactional(readOnly = true)
    public byte[] exportElevageExcel(Long fermeId, LocalDate debut, LocalDate fin) {
        loadFerme(fermeId);
        LocalDate d = debut != null ? debut : LocalDate.now().minusDays(30);
        LocalDate f = fin != null ? fin : LocalDate.now();

        List<Lot> lots = lotRepository.findByFermeIdOrderByDateArriveeDesc(fermeId);
        List<ReleveQuotidien> releves = releveRepository
                .findByFermeIdAndDateReleveBetweenOrderByDateReleveAsc(fermeId, d, f);

        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle hdrStyle = excelHeaderStyle(wb);

            // Feuille 1 : Lots
            Sheet shLots = wb.createSheet("Lots");
            writeExcelHeader(shLots, hdrStyle, "Code Lot", "Bâtiment", "Souche", "Date Arrivée", "Effectif Initial", "Effectif Présent", "Phase", "Coût Achat");
            int rowIdx = 1;
            for (Lot l : lots) {
                Row row = shLots.createRow(rowIdx++);
                row.createCell(0).setCellValue(l.getCodeLot());
                row.createCell(1).setCellValue(l.getBatiment().getCode());
                row.createCell(2).setCellValue(l.getSouche().getNom());
                row.createCell(3).setCellValue(l.getDateArrivee().toString());
                row.createCell(4).setCellValue(l.getEffectifInitial());
                row.createCell(5).setCellValue(l.getEffectifPresent());
                row.createCell(6).setCellValue(l.getPhase().name());
                row.createCell(7).setCellValue(l.getCoutAchat().doubleValue());
            }
            autoSize(shLots, 8);

            // Feuille 2 : Relevés Quotidiens
            Sheet shRel = wb.createSheet("Releves_Quotidiens");
            writeExcelHeader(shRel, hdrStyle, "Date", "Lot", "Morts", "Motif", "Réformes", "Aliment (kg)",
                    "Œufs Comm.", "Cassés", "Sales", "Petits", "TP (%)", "TM (%)", "Conso (g/sujet)");
            rowIdx = 1;
            for (ReleveQuotidien r : releves) {
                Row row = shRel.createRow(rowIdx++);
                row.createCell(0).setCellValue(r.getDateReleve().toString());
                row.createCell(1).setCellValue(r.getLot().getCodeLot());
                row.createCell(2).setCellValue(r.getNbMorts());
                row.createCell(3).setCellValue(r.getMotifMortalite() != null ? r.getMotifMortalite().name() : "");
                row.createCell(4).setCellValue(r.getNbReformes());
                row.createCell(5).setCellValue(r.getQuantiteAlimentKg().doubleValue());
                row.createCell(6).setCellValue(r.getOeufsCommercialisables());
                row.createCell(7).setCellValue(r.getOeufsFelesCasses());
                row.createCell(8).setCellValue(r.getOeufsSales());
                row.createCell(9).setCellValue(r.getOeufsPetits());
                row.createCell(10).setCellValue(r.getTauxPontePct() != null ? r.getTauxPontePct().doubleValue() : 0.0);
                row.createCell(11).setCellValue(r.getTauxMortalitePct() != null ? r.getTauxMortalitePct().doubleValue() : 0.0);
                row.createCell(12).setCellValue(r.getConsoParSujetG() != null ? r.getConsoParSujetG().doubleValue() : 0.0);
            }
            autoSize(shRel, 13);

            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Erreur lors de l'export Excel élevage.", ex);
        }
    }

    // =========================================================================
    // RAPPORT VENTES & FINANCES : PDF & EXCEL
    // =========================================================================

    @Transactional(readOnly = true)
    public byte[] exportVentesPdf(Long fermeId, LocalDate debut, LocalDate fin) {
        Ferme ferme = loadFerme(fermeId);
        LocalDate d = debut != null ? debut : LocalDate.now().withDayOfMonth(1);
        LocalDate f = fin != null ? fin : LocalDate.now();
        Instant start = d.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant end = f.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        List<Vente> ventes = venteRepository.findByFermeIdAndDateVenteBetweenOrderByDateVenteDesc(fermeId, start, end);
        List<ChargeExploitation> charges = chargeRepository
                .findByFermeIdAndDateDepenseBetweenOrderByDateDepenseDesc(fermeId, d, f);

        BigDecimal caTotal = ventes.stream()
                .filter(v -> v.getStatut() != StatutVente.ANNULEE)
                .map(Vente::getMontantNet)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalEncaisse = ventes.stream()
                .filter(v -> v.getStatut() != StatutVente.ANNULEE)
                .map(Vente::getMontantPaye)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCharges = charges.stream()
                .map(ChargeExploitation::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal marge = caTotal.subtract(totalCharges);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 28, 28, 28, 28);
            PdfWriter.getInstance(doc, out);
            doc.open();

            addPdfBanner(doc, "PonteTrack — Rapport Financier & Ventes", ferme.getNom() + " | Période : " + d + " au " + f);

            // Synthèse financière
            PdfPTable kpiTable = new PdfPTable(4);
            kpiTable.setWidthPercentage(100);
            addPdfHeaders(kpiTable, "Chiffre d'Affaires Net", "Encaissements", "Charges d'Exploitation", "Marge Nette");
            addPdfRow(kpiTable,
                    caTotal.toPlainString() + " FCFA",
                    totalEncaisse.toPlainString() + " FCFA",
                    totalCharges.toPlainString() + " FCFA",
                    marge.toPlainString() + " FCFA"
            );
            doc.add(kpiTable);
            doc.add(new Paragraph(" "));

            // Ventes
            doc.add(new Paragraph("1. Détail des Ventes (" + ventes.size() + ")", sectionFont()));
            doc.add(new Paragraph(" "));
            PdfPTable vTable = new PdfPTable(7);
            vTable.setWidthPercentage(100);
            addPdfHeaders(vTable, "Facture", "Date", "Client", "Net", "Payé", "Reste", "Statut");
            for (Vente v : ventes) {
                addPdfRow(vTable,
                        v.getNumeroFacture(),
                        DT_FMT.format(v.getDateVente()),
                        v.getClient().getNom(),
                        v.getMontantNet().toPlainString(),
                        v.getMontantPaye().toPlainString(),
                        v.getResteAPayer().toPlainString(),
                        v.getStatut().name()
                );
            }
            doc.add(vTable);
            doc.add(new Paragraph(" "));

            // Charges
            doc.add(new Paragraph("2. Charges d'Exploitation (" + charges.size() + ")", sectionFont()));
            doc.add(new Paragraph(" "));
            PdfPTable cTable = new PdfPTable(5);
            cTable.setWidthPercentage(100);
            addPdfHeaders(cTable, "Date", "Catégorie", "Libellé", "Lot", "Montant");
            for (ChargeExploitation c : charges) {
                addPdfRow(cTable,
                        c.getDateDepense().toString(),
                        c.getCategorie().name(),
                        c.getLibelle(),
                        c.getLot() != null ? c.getLot().getCodeLot() : "Ferme",
                        c.getMontant().toPlainString()
                );
            }
            doc.add(cTable);

            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Erreur lors de l'export PDF ventes.", ex);
        }
    }

    @Transactional(readOnly = true)
    public byte[] exportVentesExcel(Long fermeId, LocalDate debut, LocalDate fin) {
        loadFerme(fermeId);
        LocalDate d = debut != null ? debut : LocalDate.now().withDayOfMonth(1);
        LocalDate f = fin != null ? fin : LocalDate.now();
        Instant start = d.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant end = f.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();

        List<Vente> ventes = venteRepository.findByFermeIdAndDateVenteBetweenOrderByDateVenteDesc(fermeId, start, end);
        List<ChargeExploitation> charges = chargeRepository
                .findByFermeIdAndDateDepenseBetweenOrderByDateDepenseDesc(fermeId, d, f);
        List<Client> debiteurs = clientRepository
                .findByFermeIdAndEncoursCreditGreaterThanOrderByEncoursCreditDesc(fermeId, BigDecimal.ZERO);

        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle hdrStyle = excelHeaderStyle(wb);

            // Feuille 1 : Ventes
            Sheet shV = wb.createSheet("Ventes");
            writeExcelHeader(shV, hdrStyle, "Facture", "Date", "Client", "Brut", "Remise", "Net", "Payé", "Reste à Payer", "Statut");
            int rIdx = 1;
            for (Vente v : ventes) {
                Row row = shV.createRow(rIdx++);
                row.createCell(0).setCellValue(v.getNumeroFacture());
                row.createCell(1).setCellValue(DT_FMT.format(v.getDateVente()));
                row.createCell(2).setCellValue(v.getClient().getNom());
                row.createCell(3).setCellValue(v.getMontantBrut().doubleValue());
                row.createCell(4).setCellValue(v.getRemise().doubleValue());
                row.createCell(5).setCellValue(v.getMontantNet().doubleValue());
                row.createCell(6).setCellValue(v.getMontantPaye().doubleValue());
                row.createCell(7).setCellValue(v.getResteAPayer().doubleValue());
                row.createCell(8).setCellValue(v.getStatut().name());
            }
            autoSize(shV, 9);

            // Feuille 2 : Charges
            Sheet shC = wb.createSheet("Charges");
            writeExcelHeader(shC, hdrStyle, "Date", "Catégorie", "Libellé", "Lot", "Montant");
            rIdx = 1;
            for (ChargeExploitation c : charges) {
                Row row = shC.createRow(rIdx++);
                row.createCell(0).setCellValue(c.getDateDepense().toString());
                row.createCell(1).setCellValue(c.getCategorie().name());
                row.createCell(2).setCellValue(c.getLibelle());
                row.createCell(3).setCellValue(c.getLot() != null ? c.getLot().getCodeLot() : "Ferme");
                row.createCell(4).setCellValue(c.getMontant().doubleValue());
            }
            autoSize(shC, 5);

            // Feuille 3 : Créances Clients
            Sheet shCr = wb.createSheet("Creances_Clients");
            writeExcelHeader(shCr, hdrStyle, "Client", "Type", "Téléphone", "Encours Crédit");
            rIdx = 1;
            for (Client cl : debiteurs) {
                Row row = shCr.createRow(rIdx++);
                row.createCell(0).setCellValue(cl.getNom());
                row.createCell(1).setCellValue(cl.getTypeClient().name());
                row.createCell(2).setCellValue(cl.getTelephone() != null ? cl.getTelephone() : "");
                row.createCell(3).setCellValue(cl.getEncoursCredit().doubleValue());
            }
            autoSize(shCr, 4);

            wb.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Erreur lors de l'export Excel ventes.", ex);
        }
    }

    // =========================================================================
    // HELPERS PDF & EXCEL
    // =========================================================================

    private Ferme loadFerme(Long fermeId) {
        return fermeRepository.findById(fermeId)
                .orElseThrow(() -> ApiException.notFound("Ferme introuvable."));
    }

    private Font sectionFont() {
        return new Font(Font.HELVETICA, 12, Font.BOLD, VERT_PONTETRACK);
    }

    private void addPdfBanner(Document doc, String title, String subtitle) throws DocumentException {
        PdfPTable banner = new PdfPTable(1);
        banner.setWidthPercentage(100);
        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(VERT_PONTETRACK);
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(12);
        cell.addElement(new Paragraph(title, new Font(Font.HELVETICA, 16, Font.BOLD, Color.WHITE)));
        cell.addElement(new Paragraph(subtitle, new Font(Font.HELVETICA, 10, Font.NORMAL, Color.WHITE)));
        banner.addCell(cell);
        doc.add(banner);
        doc.add(new Paragraph(" "));
    }

    private void addPdfHeaders(PdfPTable table, String... headers) {
        Font f = new Font(Font.HELVETICA, 9, Font.BOLD, Color.WHITE);
        for (String h : headers) {
            PdfPCell c = new PdfPCell(new Phrase(h, f));
            c.setBackgroundColor(VERT_PONTETRACK);
            c.setPadding(6);
            c.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(c);
        }
    }

    private void addPdfRow(PdfPTable table, String... values) {
        Font f = new Font(Font.HELVETICA, 9, Font.NORMAL, Color.DARK_GRAY);
        for (String v : values) {
            PdfPCell c = new PdfPCell(new Phrase(v != null ? v : "", f));
            c.setPadding(5);
            c.setBackgroundColor(VERT_CLAIR);
            table.addCell(c);
        }
    }

    private CellStyle excelHeaderStyle(Workbook wb) {
        CellStyle style = wb.createCellStyle();
        style.setFillForegroundColor(IndexedColors.DARK_GREEN.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        org.apache.poi.ss.usermodel.Font font = wb.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        return style;
    }

    private void writeExcelHeader(Sheet sheet, CellStyle style, String... headers) {
        Row row = sheet.createRow(0);
        for (int i = 0; i < headers.length; i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(style);
        }
    }

    private void autoSize(Sheet sheet, int colCount) {
        for (int i = 0; i < colCount; i++) {
            sheet.autoSizeColumn(i);
        }
    }
}
