package com.example.rankisa.service;

import com.example.rankisa.payment.Payment;
import com.example.rankisa.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class RazorpayService {
    private static final String API = "https://api.razorpay.com/v1";
    private final String mode;
    private final String keyId;
    private final String keySecret;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final PaymentRepository paymentRepository;

    public RazorpayService(
            @Value("${rankisa.payment.mode:mock}") String mode,
            @Value("${rankisa.payment.razorpay.key-id:}") String keyId,
            @Value("${rankisa.payment.razorpay.key-secret:}") String keySecret,
            ObjectMapper objectMapper,
            PaymentRepository paymentRepository) {
        this.mode = mode.trim().toLowerCase(Locale.ROOT);
        this.keyId = keyId == null ? "" : keyId.trim();
        this.keySecret = keySecret == null ? "" : keySecret.trim();
        this.objectMapper = objectMapper;
        this.paymentRepository = paymentRepository;
        this.restClient = RestClient.create();
        if (!this.mode.equals("mock") && !this.mode.equals("razorpay")) {
            throw new IllegalArgumentException("rankisa.payment.mode must be either mock or razorpay.");
        }
    }

    public boolean isMockMode() {
        return mode.equals("mock");
    }

    public String providerName() {
        return isMockMode() ? "MOCK" : "RAZORPAY";
    }

    public void requireConfiguration() {
        if (!isMockMode() && (keyId.isBlank() || keySecret.isBlank())) {
            throw new IllegalStateException("Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET before taking payments.");
        }
    }

    public Checkout checkout(Payment payment, String description, String learnerName, String email) {
        if (isMockMode()) {
            return new Checkout(true, "/payment/mock/" + payment.transactionId(),
                    null, null, 0, null, null, null, payment.examCode());
        }
        requireConfiguration();
        if (payment == null || !"RAZORPAY".equals(payment.provider()) || !payment.pending()) {
            throw new IllegalArgumentException("This transaction is not awaiting a Razorpay payment.");
        }
        String orderId = payment.gatewayPaymentId();
        if (orderId == null || !orderId.startsWith("order_")) {
            orderId = createOrder(payment);
            paymentRepository.rememberGatewayOrder(payment.transactionId(), orderId, System.currentTimeMillis());
        }
        String name = learnerName == null || learnerName.isBlank() ? "Learner" : learnerName.trim();
        return new Checkout(false, null, keyId, orderId, paise(payment.amountRupees()),
                description, name, email, payment.examCode());
    }

    public String verify(Payment payment, String orderId, String paymentId, String signature) {
        if (payment == null || !"RAZORPAY".equals(payment.provider())) {
            throw new IllegalArgumentException("This transaction is not a Razorpay payment.");
        }
        if (payment.paid()) {
            return payment.gatewayPaymentId();
        }
        if (!payment.pending()) {
            throw new IllegalStateException("This payment is no longer pending.");
        }
        if (orderId == null || !orderId.equals(payment.gatewayPaymentId())) {
            throw new IllegalArgumentException("This payment does not match the Razorpay order.");
        }
        if (!validSignature(orderId, paymentId, signature, keySecret)) {
            throw new IllegalArgumentException("Razorpay returned an invalid payment signature.");
        }
        Map<String, Object> confirmed = confirmCaptured(payment, orderId, paymentId);
        Object confirmedId = confirmed.get("id");
        if (confirmedId == null || !paymentId.equals(confirmedId.toString())) {
            throw new IllegalStateException("Razorpay confirmed a different payment.");
        }
        return paymentId;
    }

    static String sign(String orderId, String paymentId, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException | InvalidKeyException exception) {
            throw new IllegalStateException("Razorpay signature could not be checked.", exception);
        }
    }

    static boolean validSignature(String orderId, String paymentId, String signature, String secret) {
        if (orderId == null || paymentId == null || signature == null || secret == null || secret.isBlank()) {
            return false;
        }
        if (!orderId.matches("order_[A-Za-z0-9]+") || !paymentId.matches("pay_[A-Za-z0-9]+")) {
            return false;
        }
        byte[] expected = sign(orderId, paymentId, secret).getBytes(StandardCharsets.US_ASCII);
        byte[] actual = signature.trim().getBytes(StandardCharsets.US_ASCII);
        return expected.length == actual.length && MessageDigest.isEqual(expected, actual);
    }

    private String createOrder(Payment payment) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", paise(payment.amountRupees()));
        body.put("currency", "INR");
        body.put("receipt", payment.transactionId());
        body.put("notes", Map.of(
                "exam_code", payment.examCode(),
                "transaction_id", payment.transactionId()));
        Map<String, Object> response = post("/orders", body);
        Object id = response.get("id");
        if (id == null || !id.toString().startsWith("order_")) {
            throw new IllegalStateException("Razorpay did not return an order for this checkout.");
        }
        return id.toString();
    }

    private Map<String, Object> confirmCaptured(Payment payment, String orderId, String paymentId) {
        Map<String, Object> remote = get("/payments/" + paymentId);
        String status = String.valueOf(remote.get("status"));
        if ("authorized".equals(status)) {
            remote = post("/payments/" + paymentId + "/capture", Map.of(
                    "amount", paise(payment.amountRupees()),
                    "currency", "INR"));
            status = String.valueOf(remote.get("status"));
        }
        if (!"captured".equals(status)) {
            throw new IllegalStateException("Razorpay has not captured this payment.");
        }
        if (!"INR".equals(remote.get("currency")) || !orderId.equals(String.valueOf(remote.get("order_id")))) {
            throw new IllegalStateException("Razorpay payment details do not match this checkout.");
        }
        if (number(remote.get("amount")) != paise(payment.amountRupees())) {
            throw new IllegalStateException("Razorpay captured a different amount.");
        }
        return remote;
    }

    private Map<String, Object> get(String path) {
        return read(exchange(path, null));
    }

    private Map<String, Object> post(String path, Map<String, Object> body) {
        return read(exchange(path, body));
    }

    private String exchange(String path, Map<String, Object> body) {
        try {
            var request = body == null
                    ? restClient.get().uri(API + path)
                    : restClient.post().uri(API + path).contentType(MediaType.APPLICATION_JSON).body(write(body));
            String response = request.headers(headers -> headers.setBasicAuth(keyId, keySecret))
                    .retrieve()
                    .body(String.class);
            if (response == null || response.isBlank()) {
                throw new IllegalStateException("Razorpay returned an empty response.");
            }
            return response;
        } catch (RestClientException exception) {
            throw new IllegalStateException("Razorpay could not confirm the payment. The exam has not been activated.",
                    exception);
        }
    }

    private String write(Map<String, Object> body) {
        try {
            return objectMapper.writeValueAsString(body);
        } catch (JacksonException exception) {
            throw new IllegalStateException("The Razorpay request could not be prepared.", exception);
        }
    }

    private Map<String, Object> read(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {
            });
        } catch (JacksonException exception) {
            throw new IllegalStateException("Razorpay returned an invalid response.", exception);
        }
    }

    private static int paise(int amountRupees) {
        try {
            return Math.toIntExact(Math.multiplyExact(amountRupees, 100L));
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("The exam fee cannot be sent to Razorpay.");
        }
    }

    private static long number(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        throw new IllegalStateException("Razorpay returned an invalid amount.");
    }

    public record Checkout(boolean mock, String actionUrl, String keyId, String orderId, int amountPaise,
                           String description, String learnerName, String email, String examCode) {
    }
}
