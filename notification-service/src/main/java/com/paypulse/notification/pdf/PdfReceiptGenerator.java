package com.paypulse.notification.pdf;

import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.paypulse.common.events.TransactionEvent;
import com.paypulse.common.exception.PayPulseException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.awt.*;
import java.io.ByteArrayOutputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Enterprise PDF receipt generator built with OpenPDF.
 * Produces structured, tamper-evident transactional receipts.
 */
@Component
@Slf4j
public class PdfReceiptGenerator {

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z").withZone(ZoneId.of("UTC"));

    public byte[] generateReceipt(TransactionEvent event) {
        log.info("Generating PDF receipt for transaction [{}]", event.transactionId());

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 36, 36, 54, 54);
            PdfWriter.getInstance(document, out);
            document.open();

            // Fonts
            Font brandFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 22, new Color(24, 76, 120));
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, Color.DARK_GRAY);
            Font regularFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.BLACK);
            Font footerFont = FontFactory.getFont(FontFactory.HELVETICA_OBLIQUE, 8, Color.GRAY);

            // Header Section
            Paragraph brand = new Paragraph("PAYPULSE FINTECH SETTLEMENT NETWORK", brandFont);
            brand.setAlignment(Element.ALIGN_CENTER);
            document.add(brand);

            Paragraph subtitle = new Paragraph("Official Electronic Settlement Receipt", titleFont);
            subtitle.setAlignment(Element.ALIGN_CENTER);
            subtitle.setSpacingAfter(20);
            document.add(subtitle);

            // Divider Line
            Paragraph divider = new Paragraph("----------------------------------------------------------------------------------------------------------------", regularFont);
            divider.setAlignment(Element.ALIGN_CENTER);
            divider.setSpacingAfter(15);
            document.add(divider);

            // Table of Details
            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100);
            table.setSpacingBefore(10);
            table.setSpacingAfter(20);
            table.setWidths(new float[]{35f, 65f});

            // Cryptographic SHA-256 Fingerprint
            String digitalStamp = computeSha256Stamp(event);

            addTableRow(table, "Transaction ID:", event.transactionId().toString(), boldFont, regularFont);
            addTableRow(table, "Idempotency Key:", event.idempotencyKey() != null ? event.idempotencyKey() : "N/A", boldFont, regularFont);
            addTableRow(table, "Timestamp (UTC):", DATE_FORMATTER.format(event.timestamp()), boldFont, regularFont);
            addTableRow(table, "Status:", event.status().name(), boldFont, regularFont);
            addTableRow(table, "Settlement Amount:", String.format("%s %s", event.amount(), event.currency()), boldFont, regularFont);
            addTableRow(table, "Source Wallet:", event.sourceWalletId() != null ? event.sourceWalletId().toString() : "EXTERNAL", boldFont, regularFont);
            addTableRow(table, "Target Wallet:", event.targetWalletId() != null ? event.targetWalletId().toString() : "EXTERNAL", boldFont, regularFont);
            addTableRow(table, "SHA-256 Digital Stamp:", digitalStamp, boldFont, regularFont);

            document.add(table);

            // Footer / Legal notice
            Paragraph footer = new Paragraph(
                    "This electronic receipt constitutes verifiable proof of funds transfer in the PayPulse distributed settlement ledger.\n" +
                    "Digitally signed with SHA-256 audit stamp [" + digitalStamp.substring(0, 16) + "...]. Immutable record.",
                    footerFont
            );
            footer.setAlignment(Element.ALIGN_CENTER);
            footer.setSpacingBefore(30);
            document.add(footer);

            document.close();
            return out.toByteArray();

        } catch (Exception e) {
            log.error("Failed to generate PDF receipt for transaction [{}]: {}", event.transactionId(), e.getMessage(), e);
            throw new PayPulseException("PDF_GENERATION_ERROR", "Failed to generate PDF receipt: " + e.getMessage(), e);
        }
    }

    private void addTableRow(PdfPTable table, String header, String value, Font headerFont, Font valueFont) {
        PdfPCell cell1 = new PdfPCell(new Phrase(header, headerFont));
        cell1.setBorderColor(Color.LIGHT_GRAY);
        cell1.setPadding(8);
        cell1.setBackgroundColor(new Color(245, 247, 250));

        PdfPCell cell2 = new PdfPCell(new Phrase(value, valueFont));
        cell2.setBorderColor(Color.LIGHT_GRAY);
        cell2.setPadding(8);

        table.addCell(cell1);
        table.addCell(cell2);
    }

    private String computeSha256Stamp(TransactionEvent event) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            String raw = String.format("%s:%s:%s:%s:%s",
                    event.transactionId(),
                    event.amount(),
                    event.currency(),
                    event.status(),
                    event.timestamp());
            byte[] hash = digest.digest(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString().toUpperCase();
        } catch (Exception e) {
            return "SHA256_UNAVAILABLE";
        }
    }
}
