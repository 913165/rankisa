package com.example.rankisa.controller;

import com.example.rankisa.catalog.CertificationCatalog;
import com.example.rankisa.payment.Payment;
import com.example.rankisa.service.EmailService;
import com.example.rankisa.service.InvoiceService;
import com.example.rankisa.service.PaymentService;
import com.example.rankisa.service.RazorpayService;
import com.example.rankisa.service.UserAccountService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class PaymentController {
    private static final Logger logger = LoggerFactory.getLogger(PaymentController.class);
    private final PaymentService paymentService;
    private final RazorpayService razorpayService;
    private final UserAccountService userAccountService;
    private final InvoiceService invoiceService;
    private final EmailService emailService;
    private final CertificationCatalog catalog;

    public PaymentController(PaymentService paymentService, RazorpayService razorpayService,
                             UserAccountService userAccountService, InvoiceService invoiceService,
                             EmailService emailService, CertificationCatalog catalog) {
        this.paymentService = paymentService;
        this.razorpayService = razorpayService;
        this.userAccountService = userAccountService;
        this.invoiceService = invoiceService;
        this.emailService = emailService;
        this.catalog = catalog;
    }

    @PostMapping("/exam/access/pay")
    public String beginPayment(@RequestParam String examCode, Authentication authentication, Model model,
                               RedirectAttributes redirectAttributes) {
        try {
            if (!paymentService.isMockMode()) {
                razorpayService.requireConfiguration();
            }
            Payment payment = paymentService.initiate(authentication.getName(), examCode);
            var profile = userAccountService.profile(authentication.getName());
            String learnerName = (profile.firstName() + " " + profile.lastName()).trim();
            RazorpayService.Checkout checkout = razorpayService.checkout(
                    payment, catalog.require(payment.examCode()).title(), learnerName, authentication.getName());
            if (checkout.mock()) {
                return "redirect:" + checkout.actionUrl();
            }
            model.addAttribute("checkout", checkout);
            model.addAttribute("transactionId", payment.transactionId());
            return "razorpay-checkout";
        } catch (IllegalArgumentException | IllegalStateException exception) {
            redirectAttributes.addFlashAttribute("accessError", exception.getMessage());
            return "redirect:/dashboard";
        }
    }

    @GetMapping("/payment/mock/{transactionId}")
    public String mockCheckout(@PathVariable String transactionId, Authentication authentication, Model model) {
        if (!paymentService.isMockMode()) {
            throw new IllegalStateException("Mock payments are disabled.");
        }
        Payment payment = paymentService.findForLearner(transactionId, authentication.getName());
        if (!payment.pending()) {
            return "redirect:/dashboard";
        }
        model.addAttribute("payment", payment);
        return "mock-payment";
    }

    @PostMapping("/payment/mock/{transactionId}/complete")
    public String completeMockPayment(@PathVariable String transactionId, @RequestParam boolean success,
                                      Authentication authentication, RedirectAttributes redirectAttributes) {
        if (!paymentService.isMockMode()) {
            throw new IllegalStateException("Mock payments are disabled.");
        }
        Payment payment = paymentService.findForLearner(transactionId, authentication.getName());
        if (success) {
            Payment completed = paymentService.complete(payment.transactionId(), "MOCK-" + payment.transactionId());
            boolean emailSent = sendInvoiceEmail(completed);
            redirectAttributes.addFlashAttribute("accessMessage", emailSent
                    ? "Mock payment succeeded. Your exam is ready, and your invoice was emailed."
                    : "Mock payment succeeded. Your exam is ready. The invoice email failed; download the invoice from your dashboard.");
        } else {
            paymentService.fail(payment.transactionId(), "Mock payment declined.");
            redirectAttributes.addFlashAttribute("accessError", "Mock payment failed. You can try again.");
        }
        return "redirect:/dashboard";
    }

    @PostMapping("/payment/razorpay/callback")
    public String razorpayCallback(@RequestParam String transactionId,
                                   @RequestParam("razorpay_order_id") String orderId,
                                   @RequestParam("razorpay_payment_id") String paymentId,
                                   @RequestParam("razorpay_signature") String signature,
                                   Authentication authentication,
                                   RedirectAttributes redirectAttributes) {
        try {
            Payment payment = paymentService.findForLearner(transactionId, authentication.getName());
            String confirmedPaymentId = razorpayService.verify(payment, orderId, paymentId, signature);
            Payment completed = paymentService.complete(payment.transactionId(), confirmedPaymentId);
            boolean emailSent = sendInvoiceEmail(completed);
            return "redirect:/dashboard?paymentSuccess" + (emailSent ? "" : "&invoiceEmailFailed");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            redirectAttributes.addFlashAttribute("accessError", exception.getMessage());
            return "redirect:/dashboard";
        }
    }

    @GetMapping("/payments/{transactionId}/invoice")
    public ResponseEntity<ByteArrayResource> downloadInvoice(@PathVariable String transactionId,
                                                              Authentication authentication) {
        Payment payment = paymentService.findForLearner(transactionId, authentication.getName());
        if (!payment.paid()) {
            return ResponseEntity.notFound().build();
        }
        InvoiceService.Invoice invoice = invoiceService.create(
                payment, userAccountService.fullName(payment.username()));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + invoice.invoiceNumber() + ".pdf\"")
                .body(new ByteArrayResource(invoice.pdfBytes()));
    }

    @PostMapping("/payments/{transactionId}/invoice/email")
    public String resendInvoiceEmail(@PathVariable String transactionId, Authentication authentication,
                                     RedirectAttributes redirectAttributes) {
        Payment payment = paymentService.findForLearner(transactionId, authentication.getName());
        if (!payment.paid()) {
            throw new IllegalArgumentException("An invoice is available only for a paid transaction.");
        }
        boolean emailSent = sendInvoiceEmail(payment);
        redirectAttributes.addFlashAttribute(emailSent ? "accessMessage" : "accessError",
                emailSent ? "The invoice was emailed to your account address."
                        : "The invoice email could not be sent. Please try again later.");
        return "redirect:/dashboard";
    }

    private boolean sendInvoiceEmail(Payment payment) {
        if (payment.invoiceEmailSentAt() != null) {
            return true;
        }
        try {
            String customerName = userAccountService.fullName(payment.username());
            InvoiceService.Invoice invoice = invoiceService.create(payment, customerName);
            emailService.sendInvoice(payment.username(), customerName, invoice);
            paymentService.markInvoiceEmailSent(payment.transactionId());
            return true;
        } catch (MailException | EmailService.MailPreparationException
                 | InvoiceService.InvoiceGenerationException exception) {
            logger.error("Payment succeeded, but invoice email delivery failed for transaction {}.",
                    payment.transactionId(), exception);
            return false;
        }
    }
}
