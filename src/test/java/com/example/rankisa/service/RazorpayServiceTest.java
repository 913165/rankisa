package com.example.rankisa.service;

import com.example.rankisa.payment.Payment;
import com.example.rankisa.repository.PaymentRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.mockito.Mockito.mock;

class RazorpayServiceTest {
    @Test
    void acceptsOnlyTheSignatureForThatOrderAndPayment() {
        String signature = RazorpayService.sign("order_ABC123", "pay_XYZ789", "test-secret");

        Assertions.assertTrue(RazorpayService.validSignature(
                "order_ABC123", "pay_XYZ789", signature, "test-secret"));
        Assertions.assertFalse(RazorpayService.validSignature(
                "order_ABC123", "pay_XYZ789", signature, "other-secret"));
        Assertions.assertFalse(RazorpayService.validSignature(
                "order_OTHER", "pay_XYZ789", signature, "test-secret"));
    }

    @Test
    void mockModeSkipsRazorpay() {
        RazorpayService service = new RazorpayService(
                "mock", "", "", new ObjectMapper(), mock(PaymentRepository.class));
        Payment payment = new Payment(1, "0123456789abcdef0123456789abcdef", "ada@example.com",
                "CAA", 1999, "MOCK", "PENDING", null, null, 1, 1, null);

        RazorpayService.Checkout checkout = service.checkout(payment, "Certified AI Associate", "Ada", "ada@example.com");

        Assertions.assertTrue(checkout.mock());
        Assertions.assertEquals("/payment/mock/0123456789abcdef0123456789abcdef", checkout.actionUrl());
        Assertions.assertEquals("MOCK", service.providerName());
    }
}
