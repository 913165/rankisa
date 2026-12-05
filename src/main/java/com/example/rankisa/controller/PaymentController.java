package com.example.rankisa.controller;

import com.example.rankisa.payment.Payment;
import com.example.rankisa.service.PayUService;
import com.example.rankisa.service.PaymentService;
import com.example.rankisa.service.UserAccountService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;

@Controller
public class PaymentController {
    private final PaymentService paymentService;
    private final PayUService payUService;
    private final UserAccountService userAccountService;

    public PaymentController(PaymentService paymentService, PayUService payUService,
                             UserAccountService userAccountService) {
        this.paymentService = paymentService;
        this.payUService = payUService;
        this.userAccountService = userAccountService;
    }

    @PostMapping("/exam/access/pay")
    public String beginPayment(@RequestParam String examCode, Authentication authentication, Model model,
                               RedirectAttributes redirectAttributes) {
        try {
            if (!paymentService.isMockMode()) {
                payUService.requirePayUConfiguration();
            }
            Payment payment = paymentService.initiate(authentication.getName(), examCode);
            String firstName = userAccountService.profile(authentication.getName()).firstName();
            PayUService.Checkout checkout = payUService.checkout(payment, firstName);
            if (checkout.mock()) {
                return "redirect:" + checkout.actionUrl();
            }
            model.addAttribute("checkout", checkout);
            model.addAttribute("transactionId", payment.transactionId());
            return "payu-checkout";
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
            paymentService.complete(payment.transactionId(), "MOCK-" + payment.transactionId());
            redirectAttributes.addFlashAttribute("accessMessage", "Mock payment succeeded. Your exam is ready.");
        } else {
            paymentService.fail(payment.transactionId(), "Mock payment declined.");
            redirectAttributes.addFlashAttribute("accessError", "Mock payment failed. You can try again.");
        }
        return "redirect:/dashboard";
    }

    @PostMapping("/payment/payu/success")
    public String payuSuccess(@RequestParam Map<String, String> fields) {
        Payment payment = paymentService.requirePayment(fields.get("txnid"));
        PayUService.VerifiedCallback callback = payUService.verifyCallback(payment, fields);
        if (!callback.successful()) {
            throw new IllegalArgumentException("PayU returned an unsuccessful status to the success callback.");
        }
        paymentService.complete(payment.transactionId(), callback.gatewayPaymentId());
        return "redirect:/dashboard?paymentSuccess";
    }

    @PostMapping("/payment/payu/failure")
    public String payuFailure(@RequestParam Map<String, String> fields) {
        Payment payment = paymentService.requirePayment(fields.get("txnid"));
        PayUService.VerifiedCallback callback = payUService.verifyCallback(payment, fields);
        if (callback.successful()) {
            throw new IllegalArgumentException("PayU returned a successful status to the failure callback.");
        }
        paymentService.fail(payment.transactionId(), "PayU payment was not successful.");
        return "redirect:/dashboard?paymentFailed=" + payment.examCode();
    }
}
