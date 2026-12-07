package com.example.rankisa.service;

import com.example.rankisa.payment.Payment;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.HashMap;
import java.util.Map;

class PayUServiceTest {
    private static final String KEY = "test-key";
    private static final String SALT = "test-salt";
    private static final String TRANSACTION_ID = "0123456789abcdef0123456789abcdef";
    private static final String EMAIL = "ada@example.com";
    private static final String PRODUCT = "RANKISA CAA Certification Exam";

    private final PayUService payUService =
            new PayUService("payu", "test", KEY, SALT, "https://rankisa.example",
                    new ObjectMapper());

    @Test
    void generatesRequestAndVerificationHashes() {
        Assertions.assertEquals(
                "55d97e4543c64f5a08ced35fb4ffef762dddc77c1d97310dc2d425ecc5c6c0dc33771d93573e7ff9046b11c20e847136e195becdf7cef531bf5991c07f9c4fb1",
                PayUService.generatePaymentHash(KEY, "tx123", "1999.00", PRODUCT,
                        "Ada", EMAIL, "CAA", "", "", "", "", SALT));
        Assertions.assertEquals(
                "075c878d428609c2254786fbd6f58d438daf9197fdf85a3df88ab4d5699b1f51cb22a43ccdc1e6ad7977ee0ea7dcaeb36c1b0f463c097969447983abb5c7fb7c",
                PayUService.generateVerifyPaymentHash(KEY, "tx123", SALT));
        Assertions.assertEquals(
                "ff1ce323cdb46744369680764aad89e8d445531715c18c0c301bd1d12a33362cbd62ca3678b5220ef155baa0214acd2af7c7f802dbe8b0c9b4a062e9f9fb3ad7",
                PayUService.generateResponseHash(SALT, "success", "CAA",
                        "", "", "", "", EMAIL, "Ada", PRODUCT, "1999.00", "tx123", KEY, null));
    }

    @Test
    void validatesCallbackSignatureAndCheckoutIdentityBeforeAcceptingFailure() {
        Payment payment = new Payment(1, TRANSACTION_ID, EMAIL, "CAA", 1999,
                "PAYU", "PENDING", null, null, 1, 1, null);
        Map<String, String> fields = new HashMap<>(Map.of(
                "key", KEY,
                "txnid", TRANSACTION_ID,
                "amount", "1999.00",
                "productinfo", PRODUCT,
                "firstname", "Ada",
                "email", EMAIL,
                "udf1", "CAA",
                "status", "failure",
                "mihpayid", "gateway-id"));
        fields.put("hash", PayUService.generateResponseHash(SALT, "failure", "CAA",
                "", "", "", "", EMAIL, "Ada", PRODUCT, "1999.00", TRANSACTION_ID, KEY, null));

        Assertions.assertFalse(payUService.verifyCallback(payment, fields).successful());

        fields.put("hash", "invalid");
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> payUService.verifyCallback(payment, fields));

        fields.put("amount", "1.00");
        fields.put("hash", PayUService.generateResponseHash(SALT, "failure", "CAA",
                "", "", "", "", EMAIL, "Ada", PRODUCT, "1.00", TRANSACTION_ID, KEY, null));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> payUService.verifyCallback(payment, fields));
    }
}
