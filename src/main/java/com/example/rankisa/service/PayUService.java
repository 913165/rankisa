package com.example.rankisa.service;

import com.example.rankisa.payment.Payment;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class PayUService {
    private final String mode;
    private final String environment;
    private final String merchantKey;
    private final String merchantSalt;
    private final String publicBaseUrl;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public PayUService(
            @Value("${rankisa.payment.mode:mock}") String mode,
            @Value("${rankisa.payment.payu.environment:test}") String environment,
            @Value("${rankisa.payment.payu.merchant-key:}") String merchantKey,
            @Value("${rankisa.payment.payu.merchant-salt:}") String merchantSalt,
            @Value("${rankisa.public-base-url:http://localhost:8080}") String publicBaseUrl,
            ObjectMapper objectMapper) {
        this.mode = mode.trim().toLowerCase(Locale.ROOT);
        this.environment = environment.trim().toLowerCase(Locale.ROOT);
        this.merchantKey = merchantKey;
        this.merchantSalt = merchantSalt;
        this.publicBaseUrl = publicBaseUrl.trim().replaceAll("/+$", "");
        this.restClient = RestClient.create();
        this.objectMapper = objectMapper;
        if (!this.mode.equals("mock") && !this.mode.equals("payu")) {
            throw new IllegalArgumentException("rankisa.payment.mode must be either mock or payu.");
        }
        if (!this.environment.equals("test") && !this.environment.equals("production")) {
            throw new IllegalArgumentException("PAYU_ENVIRONMENT must be either test or production.");
        }
    }

    public boolean isMockMode() {
        return mode.equals("mock");
    }

    public String providerName() {
        return isMockMode() ? "MOCK" : "PAYU";
    }

    public void requirePayUConfiguration() {
        if (!isMockMode()) {
            requireCredentials();
        }
    }

    public Checkout checkout(Payment payment, String firstName) {
        if (isMockMode()) {
            return new Checkout(true, "/payment/mock/" + payment.transactionId(), Map.of());
        }
        requireCredentials();
        String txnId = payment.transactionId();
        String amount = amountString(payment.amountRupees());
        String productInfo = productInfo(payment.examCode());
        String safeFirstName = firstName == null || firstName.isBlank() ? "Learner" : firstName.trim();
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("key", merchantKey);
        fields.put("txnid", txnId);
        fields.put("amount", amount);
        fields.put("productinfo", productInfo);
        fields.put("firstname", safeFirstName);
        fields.put("email", payment.username());
        fields.put("udf1", payment.examCode());
        fields.put("udf2", "");
        fields.put("udf3", "");
        fields.put("udf4", "");
        fields.put("udf5", "");
        fields.put("surl", publicBaseUrl + "/payment/payu/success");
        fields.put("furl", publicBaseUrl + "/payment/payu/failure");
        fields.put("hash", generatePaymentHash(merchantKey, txnId, amount, productInfo,
                safeFirstName, payment.username(), payment.examCode(), "", "", "", "", merchantSalt));
        return new Checkout(false, paymentUrl(), Map.copyOf(fields));
    }

    public VerifiedCallback verifyCallback(Payment payment, Map<String, String> fields) {
        if (payment == null || !"PAYU".equals(payment.provider())) {
            throw new IllegalArgumentException("This transaction is not a PayU payment.");
        }
        requireCredentials();
        String key = required(fields, "key");
        String txnId = required(fields, "txnid");
        String amount = required(fields, "amount");
        String productInfo = required(fields, "productinfo");
        String firstName = required(fields, "firstname");
        String email = required(fields, "email");
        String responseStatus = required(fields, "status");
        String status = responseStatus.toLowerCase(Locale.ROOT);
        String actualHash = required(fields, "hash");
        String udf1 = fields.getOrDefault("udf1", "");
        String udf2 = fields.getOrDefault("udf2", "");
        String udf3 = fields.getOrDefault("udf3", "");
        String udf4 = fields.getOrDefault("udf4", "");
        String udf5 = fields.getOrDefault("udf5", "");

        String additionalCharges = fields.getOrDefault("additional_charges", fields.get("additionalCharges"));
        String expectedHash = generateResponseHash(merchantSalt, responseStatus, udf1, udf2, udf3, udf4, udf5,
                email, firstName, productInfo, amount, txnId, key, additionalCharges);
        if (!constantTimeEquals(expectedHash, actualHash)) {
            throw new IllegalArgumentException("PayU returned an invalid payment signature.");
        }
        if (!constantTimeEquals(merchantKey, key)
                || !payment.transactionId().equals(txnId)
                || !payment.username().equalsIgnoreCase(email)
                || !payment.examCode().equals(udf1)
                || !productInfo(payment.examCode()).equals(productInfo)
                || !amountMatches(payment.amountRupees(), amount)) {
            throw new IllegalArgumentException("PayU payment details do not match this checkout.");
        }

        boolean successful = status.equals("success");
        if (successful) {
            verifyWithPayU(txnId, payment);
        }
        return new VerifiedCallback(successful, fields.getOrDefault("mihpayid", ""));
    }

    public static String generatePaymentHash(String key, String txnId, String amount, String productInfo,
                                             String firstName, String email, String udf1, String udf2,
                                             String udf3, String udf4, String udf5, String salt) {
        return sha512(String.join("|", key, txnId, amount, productInfo, firstName, email, udf1, udf2, udf3,
                udf4, udf5, "", "", "", "", "", salt));
    }

    public static String generateResponseHash(String salt, String status, String udf1, String udf2,
                                              String udf3, String udf4, String udf5, String email,
                                              String firstName, String productInfo, String amount,
                                              String txnId, String key, String additionalCharges) {
        List<String> values = new ArrayList<>();
        if (additionalCharges != null && !additionalCharges.isBlank()) {
            values.add(additionalCharges);
        }
        values.add(salt);
        values.add(status);
        values.addAll(List.of("", "", "", "", ""));
        values.addAll(List.of(udf5, udf4, udf3, udf2, udf1, email, firstName, productInfo, amount, txnId, key));
        return sha512(String.join("|", values));
    }

    public static String generateVerifyPaymentHash(String key, String transactionId, String salt) {
        return sha512(String.join("|", key, "verify_payment", transactionId, salt));
    }

    private void verifyWithPayU(String txnId, Payment payment) {
        requireCredentials();
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("key", merchantKey);
        body.add("command", "verify_payment");
        body.add("var1", txnId);
        body.add("hash", generateVerifyPaymentHash(merchantKey, txnId, merchantSalt));
        String response;
        try {
            response = restClient.post()
                    .uri(verificationUrl())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(body)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException exception) {
            throw new IllegalStateException("PayU could not verify the payment. The exam has not been activated.",
                    exception);
        }
        if (response == null || response.isBlank()) {
            throw new IllegalStateException("PayU returned an empty payment verification response.");
        }
        Map<String, Object> verification;
        try {
            verification = objectMapper.readValue(response, new TypeReference<>() {});
        } catch (JacksonException exception) {
            throw new IllegalStateException("PayU returned an invalid payment verification response.", exception);
        }
        Object detailsValue = verification.get("transaction_details");
        if (!(detailsValue instanceof Map<?, ?> details)) {
            throw new IllegalStateException("PayU did not return transaction details for this payment.");
        }
        Object transactionValue = details.get(txnId);
        if (!(transactionValue instanceof Map<?, ?> transaction)) {
            throw new IllegalStateException("PayU could not find this transaction.");
        }
        String verifiedStatus = stringValue(transaction.get("status"));
        String verifiedTxnId = stringValue(transaction.get("txnid"));
        String verifiedAmount = stringValue(transaction.get("amt"));
        if (!"success".equalsIgnoreCase(verifiedStatus)
                || !txnId.equals(verifiedTxnId)
                || !amountMatches(payment.amountRupees(), verifiedAmount)) {
            throw new IllegalStateException("PayU has not confirmed the expected successful payment.");
        }
    }

    private String paymentUrl() {
        return environment.equals("test") ? "https://test.payu.in/_payment" : "https://secure.payu.in/_payment";
    }

    private String verificationUrl() {
        return environment.equals("test")
                ? "https://test.payu.in/merchant/postservice?form=2"
                : "https://info.payu.in/merchant/postservice?form=2";
    }

    private void requireCredentials() {
        if (merchantKey.isBlank() || merchantSalt.isBlank()) {
            throw new IllegalStateException("Set PAYU_MERCHANT_KEY and PAYU_MERCHANT_SALT before enabling PayU.");
        }
    }

    private static String productInfo(String examCode) {
        return "RANKISA " + examCode + " Certification Exam";
    }

    private static String required(Map<String, String> fields, String name) {
        String value = fields.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("PayU response is missing " + name + ".");
        }
        return value;
    }

    private static String amountString(int amountRupees) {
        return BigDecimal.valueOf(amountRupees).setScale(2).toPlainString();
    }

    private static boolean amountMatches(int expectedRupees, String actualAmount) {
        try {
            return new BigDecimal(actualAmount).compareTo(BigDecimal.valueOf(expectedRupees)) == 0;
        } catch (NumberFormatException | NullPointerException exception) {
            return false;
        }
    }

    private static String stringValue(Object value) {
        return value == null ? "" : value.toString();
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII),
                actual.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII));
    }

    private static String sha512(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-512").digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(digest.length * 2);
            for (byte value : digest) {
                result.append(String.format(Locale.ROOT, "%02x", value & 0xff));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-512 is unavailable.", exception);
        }
    }

    public record Checkout(boolean mock, String actionUrl, Map<String, String> fields) {}

    public record VerifiedCallback(boolean successful, String gatewayPaymentId) {}
}
