package com.example.rankisa.service;

import com.example.rankisa.catalog.CertificationCatalog;
import com.example.rankisa.payment.Payment;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class InvoiceServiceTest {
    private final InvoiceService invoiceService = new InvoiceService(
            new CertificationCatalog(999, 1999, 1999, 1999, 1999,
                    1999, 1999, 1999, 1999, 1999, 1999, 1999, 1999, 1999),
            "");

    @Test
    void createsPdfInvoiceWithCorrectInclusiveGstBreakup() throws Exception {
        Payment payment = new Payment(1, "0123456789abcdef0123456789abcdef",
                "ada@example.com", "CAA", 999, "PAYU", "PAID",
                "gateway-id", null, 1_765_000_000_000L, 1_765_000_000_000L, null);

        InvoiceService.Invoice invoice = invoiceService.create(payment, "Ada Lovelace");

        Assertions.assertEquals("846.61", invoice.taxableAmount().toPlainString());
        Assertions.assertEquals("152.39", invoice.gstAmount().toPlainString());
        Assertions.assertEquals("999.00", invoice.totalAmount().toPlainString());
        Assertions.assertTrue(invoice.pdfBytes().length > 0);
        try (var document = Loader.loadPDF(invoice.pdfBytes())) {
            String text = new PDFTextStripper().getText(document);
            Assertions.assertTrue(text.contains("Actual Exam Price (Base Price)"));
            Assertions.assertTrue(text.contains("846.61"));
            Assertions.assertTrue(text.contains("GST (18%)"));
            Assertions.assertTrue(text.contains("152.39"));
            Assertions.assertTrue(text.contains("999.00"));
            Assertions.assertTrue(text.contains("INVOICE"));
            Assertions.assertTrue(document.getPage(0).getResources().getXObjectNames().iterator().hasNext());
        }
    }

    @Test
    void rejectsInvoiceGenerationForUnpaidPayment() {
        Payment payment = new Payment(1, "0123456789abcdef0123456789abcdef",
                "ada@example.com", "CAA", 999, "PAYU", "PENDING",
                null, null, 1, 1, null);

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> invoiceService.create(payment, "Ada Lovelace"));
    }
}
