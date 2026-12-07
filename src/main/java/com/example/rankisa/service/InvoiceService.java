package com.example.rankisa.service;

import com.example.rankisa.catalog.CertificationCatalog;
import com.example.rankisa.payment.Payment;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class InvoiceService {
    private static final PDType1Font REGULAR_FONT =
            new PDType1Font(Standard14Fonts.FontName.HELVETICA);
    private static final PDType1Font BOLD_FONT =
            new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    private static final BigDecimal GST_RATE = new BigDecimal("0.18");
    private static final BigDecimal GST_DIVISOR = BigDecimal.ONE.add(GST_RATE);
    private static final DateTimeFormatter INVOICE_DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH);
    private static final float NAVY_R = 9f / 255f;
    private static final float NAVY_G = 43f / 255f;
    private static final float NAVY_B = 91f / 255f;
    private static final float RED_R = 235f / 255f;
    private static final float RED_G = 48f / 255f;
    private static final float RED_B = 66f / 255f;
    private static final float MUTED_R = 84f / 255f;
    private static final float MUTED_G = 98f / 255f;
    private static final float MUTED_B = 118f / 255f;
    private static final float PANEL_R = 244f / 255f;
    private static final float PANEL_G = 247f / 255f;
    private static final float PANEL_B = 252f / 255f;
    private static final float LINE_R = 214f / 255f;
    private static final float LINE_G = 222f / 255f;
    private static final float LINE_B = 232f / 255f;

    private final CertificationCatalog catalog;
    private final String sellerGstin;

    public InvoiceService(CertificationCatalog catalog,
                          @Value("${rankisa.gstin:}") String sellerGstin) {
        this.catalog = catalog;
        this.sellerGstin = sellerGstin == null ? "" : sellerGstin.trim();
    }

    public Invoice create(Payment payment, String customerName) {
        if (!payment.paid()) {
            throw new IllegalArgumentException("An invoice can only be created for a paid transaction.");
        }
        String invoiceNumber = "RKI-" + String.format(Locale.ROOT, "%08d", payment.id());
        String certificationTitle = catalog.require(payment.examCode()).title();
        return createIssued(invoiceNumber, payment.updatedAt(), customerName, payment.username(),
                certificationTitle, payment.transactionId(), payment.amountRupees());
    }

    public Invoice createIssued(String invoiceNumber, long issuedAtMillis, String customerName, String customerEmail,
                                String certificationTitle, String paymentReference, int amountRupees) {
        if (amountRupees <= 0) {
            throw new IllegalArgumentException("Invoice amount must be greater than zero.");
        }
        BigDecimal total = BigDecimal.valueOf(amountRupees).setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal taxableAmount = total.divide(GST_DIVISOR, 2, RoundingMode.HALF_UP);
        BigDecimal gstAmount = total.subtract(taxableAmount).setScale(2, RoundingMode.UNNECESSARY);
        String issueDate = Instant.ofEpochMilli(issuedAtMillis)
                .atZone(ZoneId.of("Asia/Kolkata"))
                .format(INVOICE_DATE_FORMAT);
        byte[] pdf = createPdf(invoiceNumber, issueDate, customerName, customerEmail,
                certificationTitle, paymentReference, taxableAmount, gstAmount, total);
        return new Invoice(invoiceNumber, issueDate, certificationTitle, taxableAmount, gstAmount, total, pdf);
    }

    private byte[] createPdf(String invoiceNumber, String issueDate, String customerName, String customerEmail,
                             String certificationTitle, String transactionId, BigDecimal taxableAmount,
                             BigDecimal gstAmount, BigDecimal total) {
        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            float pageWidth = page.getMediaBox().getWidth();
            float left = 40;
            float width = pageWidth - 80;
            float right = left + width;
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                fill(content, 0, 828, pageWidth, 14, NAVY_R, NAVY_G, NAVY_B);
                fill(content, 0, 824, pageWidth, 4, RED_R, RED_G, RED_B);

                PDImageXObject logo = PDImageXObject.createFromByteArray(document, logoBytes(), "rankisa-logo");
                float logoWidth = 248;
                float logoHeight = logoWidth * logo.getHeight() / logo.getWidth();
                content.drawImage(logo, left, 812 - logoHeight, logoWidth, logoHeight);

                textRight(content, BOLD_FONT, 18, right, 786, "INVOICE", NAVY_R, NAVY_G, NAVY_B);
                textRight(content, REGULAR_FONT, 9, right, 770, "Payment receipt", MUTED_R, MUTED_G, MUTED_B);
                textRight(content, BOLD_FONT, 10, right, 748, invoiceNumber, NAVY_R, NAVY_G, NAVY_B);
                textRight(content, REGULAR_FONT, 9, right, 734, issueDate, MUTED_R, MUTED_G, MUTED_B);

                List<String> titleLines = wrap(certificationTitle, REGULAR_FONT, 10, 230);
                float panelTop = 800 - logoHeight - 18;
                float panelHeight = 86 + (titleLines.size() * 14f) + (sellerGstin.isBlank() ? 0 : 28);
                float panelBottom = panelTop - panelHeight;
                fill(content, left, panelBottom, width, panelHeight, PANEL_R, PANEL_G, PANEL_B);
                strokeRect(content, left, panelBottom, width, panelHeight);

                float labelY = panelTop - 20;
                text(content, BOLD_FONT, 8, left + 16, labelY, "BILLED TO", RED_R, RED_G, RED_B);
                text(content, BOLD_FONT, 12, left + 16, labelY - 18, customerName, NAVY_R, NAVY_G, NAVY_B);
                text(content, REGULAR_FONT, 10, left + 16, labelY - 34, customerEmail, MUTED_R, MUTED_G, MUTED_B);

                float columnX = left + 268;
                text(content, BOLD_FONT, 8, columnX, labelY, "CERTIFICATION", RED_R, RED_G, RED_B);
                float lineY = labelY - 18;
                for (String line : titleLines) {
                    text(content, REGULAR_FONT, 10, columnX, lineY, line, NAVY_R, NAVY_G, NAVY_B);
                    lineY -= 14;
                }
                text(content, BOLD_FONT, 8, columnX, lineY - 6, "PAYMENT REFERENCE", RED_R, RED_G, RED_B);
                text(content, REGULAR_FONT, 10, columnX, lineY - 22, transactionId, NAVY_R, NAVY_G, NAVY_B);
                if (!sellerGstin.isBlank()) {
                    text(content, BOLD_FONT, 8, left + 16, labelY - 58, "SELLER GSTIN", RED_R, RED_G, RED_B);
                    text(content, REGULAR_FONT, 10, left + 16, labelY - 74, sellerGstin, NAVY_R, NAVY_G, NAVY_B);
                }

                float tableTop = panelBottom - 26;
                fill(content, left, tableTop - 24, width, 24, NAVY_R, NAVY_G, NAVY_B);
                text(content, BOLD_FONT, 9, left + 12, tableTop - 16, "DESCRIPTION", 1, 1, 1);
                textRight(content, BOLD_FONT, 9, right - 12, tableTop - 16, "AMOUNT (INR)", 1, 1, 1);

                float rowY = tableTop - 46;
                amountRow(content, left, right, rowY, width, false,
                        "Actual Exam Price (Base Price)", money(taxableAmount));
                amountRow(content, left, right, rowY - 28, width, false, "GST (18%)", money(gstAmount));
                amountRow(content, left, right, rowY - 56, width, true,
                        "Total Price (Including GST)", money(total));

                text(content, REGULAR_FONT, 9, left, rowY - 92,
                        "The amount paid is inclusive of GST at 18%. This invoice confirms successful payment.",
                        MUTED_R, MUTED_G, MUTED_B);
                text(content, REGULAR_FONT, 10, left, rowY - 114, "Thank you for choosing RANKISA.",
                        NAVY_R, NAVY_G, NAVY_B);
                fill(content, 0, 0, pageWidth, 8, NAVY_R, NAVY_G, NAVY_B);
                fill(content, 0, 8, pageWidth, 3, RED_R, RED_G, RED_B);
            }
            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new InvoiceGenerationException("Could not generate the payment invoice.", exception);
        }
    }

    private static void amountRow(PDPageContentStream content, float left, float right, float baseline,
                                  float width, boolean total, String label, String amount) throws IOException {
        if (total) {
            fill(content, left, baseline - 8, width, 26, 232f / 255f, 238f / 255f, 248f / 255f);
        } else {
            content.setStrokingColor(LINE_R, LINE_G, LINE_B);
            content.setLineWidth(0.6f);
            content.moveTo(left, baseline - 8);
            content.lineTo(right, baseline - 8);
            content.stroke();
        }
        PDType1Font font = total ? BOLD_FONT : REGULAR_FONT;
        text(content, font, total ? 11 : 10, left + 12, baseline, label, NAVY_R, NAVY_G, NAVY_B);
        textRight(content, font, total ? 11 : 10, right - 12, baseline, amount, NAVY_R, NAVY_G, NAVY_B);
    }

    private static byte[] logoBytes() throws IOException {
        try (InputStream input = InvoiceService.class.getResourceAsStream("/invoice/rankisa-logo.png")) {
            if (input == null) {
                throw new IOException("RANKISA logo is missing.");
            }
            return input.readAllBytes();
        }
    }

    private static void fill(PDPageContentStream content, float x, float y, float width, float height,
                             float red, float green, float blue) throws IOException {
        content.setNonStrokingColor(red, green, blue);
        content.addRect(x, y, width, height);
        content.fill();
    }

    private static void strokeRect(PDPageContentStream content, float x, float y, float width, float height)
            throws IOException {
        content.setStrokingColor(LINE_R, LINE_G, LINE_B);
        content.setLineWidth(0.8f);
        content.addRect(x, y, width, height);
        content.stroke();
    }

    private static void text(PDPageContentStream content, PDType1Font font, float size,
                             float x, float y, String value, float red, float green, float blue) throws IOException {
        content.beginText();
        content.setNonStrokingColor(red, green, blue);
        content.setFont(font, size);
        content.newLineAtOffset(x, y);
        content.showText(ascii(value));
        content.endText();
    }

    private static void textRight(PDPageContentStream content, PDType1Font font, float size, float right,
                                  float y, String value, float red, float green, float blue) throws IOException {
        String safe = ascii(value);
        float textWidth = font.getStringWidth(safe) / 1000f * size;
        text(content, font, size, right - textWidth, y, safe, red, green, blue);
    }

    private static List<String> wrap(String value, PDType1Font font, float size, float maxWidth) throws IOException {
        List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : ascii(value).split(" ")) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (font.getStringWidth(candidate) / 1000f * size <= maxWidth) {
                current.setLength(0);
                current.append(candidate);
            } else {
                if (!current.isEmpty()) {
                    lines.add(current.toString());
                }
                current.setLength(0);
                current.append(word);
            }
        }
        if (!current.isEmpty()) {
            lines.add(current.toString());
        }
        if (lines.isEmpty()) {
            lines.add("");
        }
        return lines;
    }

    private static String ascii(String value) {
        return value.replaceAll("[^\\x20-\\x7E]", "-");
    }

    private static String money(BigDecimal amount) {
        return String.format(Locale.ROOT, "%.2f", amount);
    }

    public record Invoice(String invoiceNumber, String issueDate, String certificationTitle,
                          BigDecimal taxableAmount, BigDecimal gstAmount, BigDecimal totalAmount,
                          byte[] pdfBytes) {
    }

    public static class InvoiceGenerationException extends RuntimeException {
        public InvoiceGenerationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
