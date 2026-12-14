package com.example.rankisa.service;

import com.example.rankisa.catalog.CertificationCatalog;
import com.example.rankisa.payment.Payment;
import com.example.rankisa.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class PaymentService {
    private final PaymentRepository paymentRepository;
    private final ExamAccessService examAccessService;
    private final CertificationCatalog certificationCatalog;
    private final RazorpayService razorpayService;

    public PaymentService(PaymentRepository paymentRepository, ExamAccessService examAccessService,
                          CertificationCatalog certificationCatalog, RazorpayService razorpayService) {
        this.paymentRepository = paymentRepository;
        this.examAccessService = examAccessService;
        this.certificationCatalog = certificationCatalog;
        this.razorpayService = razorpayService;
    }

    @Transactional
    public Payment initiate(String username, String examCode) {
        String normalizedUsername = username.trim().toLowerCase(Locale.ROOT);
        String normalizedExamCode = certificationCatalog.require(examCode).code();
        ExamAccessService.AccessQuote quote = examAccessService.quote(normalizedUsername, normalizedExamCode);
        if (quote.unlocked()) {
            throw new IllegalArgumentException("This account already has access to the exam.");
        }
        if (quote.amountDue() <= 0) {
            throw new IllegalArgumentException("No payment is due for this certification.");
        }

        Payment existing = paymentRepository.findPending(normalizedUsername, normalizedExamCode).orElse(null);
        if (existing != null && existing.amountRupees() == quote.amountDue()
                && existing.provider().equals(razorpayService.providerName())) {
            return existing;
        }
        if (existing != null) {
            paymentRepository.markFailed(existing.transactionId(), "Superseded by a new checkout.", System.currentTimeMillis());
        }

        examAccessService.preparePayment(normalizedUsername, normalizedExamCode);
        String transactionId = UUID.randomUUID().toString().replace("-", "");
        long now = System.currentTimeMillis();
        paymentRepository.create(transactionId, normalizedUsername, normalizedExamCode, quote.amountDue(),
                razorpayService.providerName(), now);
        return paymentRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new IllegalStateException("The payment could not be created."));
    }

    public Payment requirePayment(String transactionId) {
        if (transactionId == null || !transactionId.matches("[a-f0-9]{32}")) {
            throw new IllegalArgumentException("Invalid payment transaction.");
        }
        return paymentRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Payment transaction not found."));
    }

    @Transactional
    public Payment complete(String transactionId, String gatewayPaymentId) {
        Payment payment = requirePayment(transactionId);
        if (payment.paid()) {
            return payment;
        }
        if (!payment.pending()) {
            throw new IllegalStateException("This payment is no longer pending.");
        }
        examAccessService.completePayment(payment.username(), payment.examCode(), payment.amountRupees());
        if (paymentRepository.markPaid(transactionId, gatewayPaymentId, System.currentTimeMillis()) != 1) {
            throw new IllegalStateException("The payment was already completed or is no longer pending.");
        }
        return requirePayment(transactionId);
    }

    @Transactional
    public Payment fail(String transactionId, String failureReason) {
        Payment payment = requirePayment(transactionId);
        if (payment.paid()) {
            return payment;
        }
        if (payment.pending()) {
            paymentRepository.markFailed(transactionId, failureReason, System.currentTimeMillis());
        }
        return requirePayment(transactionId);
    }

    public Payment findForLearner(String transactionId, String username) {
        Payment payment = requirePayment(transactionId);
        if (!payment.username().equalsIgnoreCase(username)) {
            throw new IllegalArgumentException("Payment transaction not found.");
        }
        return payment;
    }

    public Optional<Payment> latestPaidForLearner(String username, String examCode) {
        String normalizedUsername = username.trim().toLowerCase(Locale.ROOT);
        String normalizedExamCode = certificationCatalog.require(examCode).code();
        return paymentRepository.findLatestPaid(normalizedUsername, normalizedExamCode);
    }

    @Transactional
    public void markInvoiceEmailSent(String transactionId) {
        paymentRepository.markInvoiceEmailSent(transactionId, System.currentTimeMillis());
    }

    public boolean isMockMode() {
        return razorpayService.isMockMode();
    }
}
