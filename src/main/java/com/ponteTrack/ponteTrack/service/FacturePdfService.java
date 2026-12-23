package com.ponteTrack.ponteTrack.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.ponteTrack.ponteTrack.entity.Ferme;
import com.ponteTrack.ponteTrack.entity.LigneVente;
import com.ponteTrack.ponteTrack.entity.Vente;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Service
public class FacturePdfService {

    private static final Color VERT_PONTETRACK = new Color(27, 94, 32);
    private static final Color VERT_CLAIR = new Color(232, 245, 233);
    private static final Color GRIS_TEXTE = new Color(66, 66, 66);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    public byte[] genererFacturePdf(Vente vente) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = new Font(Font.HELVETICA, 18, Font.BOLD, Color.WHITE);
            Font subtitleFont = new Font(Font.HELVETICA, 10, Font.NORMAL, Color.WHITE);
            Font sectionFont = new Font(Font.HELVETICA, 11, Font.BOLD, VERT_PONTETRACK);
            Font boldFont = new Font(Font.HELVETICA, 10, Font.BOLD, Color.BLACK);
            Font regularFont = new Font(Font.HELVETICA, 10, Font.NORMAL, GRIS_TEXTE);
            Font thFont = new Font(Font.HELVETICA, 9, Font.BOLD, Color.WHITE);

            Ferme ferme = vente.getFerme();

            // En-tête
            PdfPTable header = new PdfPTable(2);
            header.setWidthPercentage(100);
            header.setWidths(new float[]{60f, 40f});

            PdfPCell leftHeader = new PdfPCell();
            leftHeader.setBackgroundColor(VERT_PONTETRACK);
            leftHeader.setBorder(Rectangle.NO_BORDER);
            leftHeader.setPadding(12);
            leftHeader.addElement(new Paragraph("PonteTrack — " + ferme.getNom(), titleFont));
            if (ferme.getLocalisation() != null) {
                leftHeader.addElement(new Paragraph(ferme.getLocalisation(), subtitleFont));
            }
            if (ferme.getTelephone() != null) {
                leftHeader.addElement(new Paragraph("Tél : " + ferme.getTelephone(), subtitleFont));
            }

            PdfPCell rightHeader = new PdfPCell();
            rightHeader.setBackgroundColor(VERT_PONTETRACK);
            rightHeader.setBorder(Rectangle.NO_BORDER);
            rightHeader.setPadding(12);
            Paragraph pFact = new Paragraph("FACTURE / BON DE LIVRAISON", new Font(Font.HELVETICA, 11, Font.BOLD, Color.WHITE));
            pFact.setAlignment(Element.ALIGN_RIGHT);
            Paragraph pNum = new Paragraph(vente.getNumeroFacture(), subtitleFont);
            pNum.setAlignment(Element.ALIGN_RIGHT);
            Paragraph pDate = new Paragraph("Date : " + DATE_FMT.format(vente.getDateVente()), subtitleFont);
            pDate.setAlignment(Element.ALIGN_RIGHT);
            rightHeader.addElement(pFact);
            rightHeader.addElement(pNum);
            rightHeader.addElement(pDate);

            header.addCell(leftHeader);
            header.addCell(rightHeader);
            doc.add(header);
            doc.add(new Paragraph(" "));

            // Infos Client & Vendeur
            PdfPTable infoTable = new PdfPTable(2);
            infoTable.setWidthPercentage(100);
            infoTable.setWidths(new float[]{50f, 50f});

            PdfPCell clientCell = new PdfPCell();
            clientCell.setBorderColor(VERT_CLAIR);
            clientCell.setBackgroundColor(VERT_CLAIR);
            clientCell.setPadding(8);
            clientCell.addElement(new Paragraph("CLIENT", sectionFont));
            clientCell.addElement(new Paragraph(vente.getClient().getNom() + " (" + vente.getClient().getTypeClient() + ")", boldFont));
            if (vente.getClient().getTelephone() != null) {
                clientCell.addElement(new Paragraph("Tél : " + vente.getClient().getTelephone(), regularFont));
            }
            if (vente.getClient().getAdresse() != null) {
                clientCell.addElement(new Paragraph("Adresse : " + vente.getClient().getAdresse(), regularFont));
            }

            PdfPCell venteCell = new PdfPCell();
            venteCell.setBorderColor(VERT_CLAIR);
            venteCell.setBackgroundColor(VERT_CLAIR);
            venteCell.setPadding(8);
            venteCell.addElement(new Paragraph("DETAILS DE LA VENTE", sectionFont));
            venteCell.addElement(new Paragraph("Statut : " + vente.getStatut().name(), boldFont));
            venteCell.addElement(new Paragraph(
                    "Commercial : " + vente.getCommercial().getPrenom() + " " + vente.getCommercial().getNom(),
                    regularFont
            ));
            venteCell.addElement(new Paragraph(
                    "Encours client actuel : " + vente.getClient().getEncoursCredit() + " FCFA",
                    regularFont
            ));

            infoTable.addCell(clientCell);
            infoTable.addCell(venteCell);
            doc.add(infoTable);
            doc.add(new Paragraph(" "));

            // Tableau des lignes de vente
            PdfPTable table = new PdfPTable(6);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{24f, 16f, 12f, 12f, 18f, 18f});

            String[] cols = {"Catégorie", "Format", "Qté", "Unités", "Prix Unit.", "Sous-Total"};
            for (String col : cols) {
                PdfPCell c = new PdfPCell(new Phrase(col, thFont));
                c.setBackgroundColor(VERT_PONTETRACK);
                c.setPadding(7);
                c.setHorizontalAlignment(Element.ALIGN_CENTER);
                table.addCell(c);
            }

            for (LigneVente l : vente.getLignes()) {
                table.addCell(cell(l.getCategorieOeuf().name(), regularFont, Element.ALIGN_LEFT));
                table.addCell(cell(l.getFormat().name(), regularFont, Element.ALIGN_CENTER));
                table.addCell(cell(String.valueOf(l.getQuantiteFormat()), regularFont, Element.ALIGN_RIGHT));
                table.addCell(cell(String.valueOf(l.getEquivalentUnites()), regularFont, Element.ALIGN_RIGHT));
                table.addCell(cell(l.getPrixUnitaire().toPlainString(), regularFont, Element.ALIGN_RIGHT));
                table.addCell(cell(l.getSousTotal().toPlainString(), boldFont, Element.ALIGN_RIGHT));
            }
            doc.add(table);
            doc.add(new Paragraph(" "));

            // Totaux
            PdfPTable totals = new PdfPTable(2);
            totals.setWidthPercentage(48);
            totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
            totals.setWidths(new float[]{55f, 45f});

            addTotalRow(totals, "Montant Brut", vente.getMontantBrut().toPlainString() + " FCFA", regularFont, regularFont, Color.WHITE);
            addTotalRow(totals, "Remise", "- " + vente.getRemise().toPlainString() + " FCFA", regularFont, regularFont, Color.WHITE);
            addTotalRow(totals, "Montant Net à Payer", vente.getMontantNet().toPlainString() + " FCFA", boldFont, boldFont, VERT_CLAIR);
            addTotalRow(totals, "Montant Payé", vente.getMontantPaye().toPlainString() + " FCFA", regularFont, boldFont, Color.WHITE);
            addTotalRow(totals, "Reste à Payer", vente.getResteAPayer().toPlainString() + " FCFA", boldFont, boldFont, new Color(255, 243, 224));

            doc.add(totals);
            doc.add(new Paragraph(" "));

            Paragraph footer = new Paragraph(
                    "Document généré automatiquement par PonteTrack — Merci pour votre confiance.",
                    new Font(Font.HELVETICA, 8, Font.ITALIC, Color.GRAY)
            );
            footer.setAlignment(Element.ALIGN_CENTER);
            doc.add(footer);

            doc.close();
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Erreur lors de la génération de la facture PDF.", ex);
        }
    }

    private PdfPCell cell(String text, Font font, int align) {
        PdfPCell c = new PdfPCell(new Phrase(text, font));
        c.setPadding(6);
        c.setHorizontalAlignment(align);
        return c;
    }

    private void addTotalRow(PdfPTable table, String label, String value, Font fLabel, Font fVal, Color bg) {
        PdfPCell c1 = new PdfPCell(new Phrase(label, fLabel));
        c1.setPadding(6);
        c1.setBackgroundColor(bg);
        PdfPCell c2 = new PdfPCell(new Phrase(value, fVal));
        c2.setPadding(6);
        c2.setHorizontalAlignment(Element.ALIGN_RIGHT);
        c2.setBackgroundColor(bg);
        table.addCell(c1);
        table.addCell(c2);
    }
}
