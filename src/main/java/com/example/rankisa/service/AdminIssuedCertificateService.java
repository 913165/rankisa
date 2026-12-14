package com.example.rankisa.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AdminIssuedCertificateService {
    private static final Pattern TOKEN_PATTERN = Pattern.compile("[A-Za-z0-9_-]{43}");
    private final JdbcTemplate jdbcTemplate;
    private final SecureRandom secureRandom = new SecureRandom();

    public AdminIssuedCertificateService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public IssuedCertificate issue(String examCode, String recipient, String firstName, String lastName) {
        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        String certificateId = "RKS-" + examCode + "-"
                + UUID.randomUUID().toString().replace("-", "").toUpperCase(java.util.Locale.ROOT);
        jdbcTemplate.update("INSERT INTO admin_issued_certificates "
                        + "(token_hash, certificate_id, exam_code, recipient, first_name, last_name, created_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?)",
                hash(token), certificateId, examCode, recipient, firstName, lastName, System.currentTimeMillis());
        return new IssuedCertificate(token, certificateId, examCode, recipient, firstName, lastName);
    }

    public Optional<CertificateDetails> findByToken(String token) {
        if (token == null || !TOKEN_PATTERN.matcher(token).matches()) {
            return Optional.empty();
        }
        List<CertificateDetails> certificates = jdbcTemplate.query(
                "SELECT certificate_id, exam_code, recipient, first_name, last_name, created_at "
                        + "FROM admin_issued_certificates WHERE token_hash = ?",
                (resultSet, rowNumber) -> new CertificateDetails(
                        resultSet.getString("certificate_id"),
                        resultSet.getString("exam_code"),
                        resultSet.getString("recipient"),
                        resultSet.getString("first_name"),
                        resultSet.getString("last_name"),
                        resultSet.getLong("created_at")),
                hash(token));
        return certificates.stream().findFirst();
    }

    public void revoke(String token) {
        if (token != null && TOKEN_PATTERN.matcher(token).matches()) {
            jdbcTemplate.update("DELETE FROM admin_issued_certificates WHERE token_hash = ?", hash(token));
        }
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }

    public record IssuedCertificate(String token, String certificateId, String examCode, String recipient,
                                    String firstName, String lastName) {
        public String fullName() {
            return firstName + " " + lastName;
        }
    }

    public record CertificateDetails(String certificateId, String examCode, String recipient,
                                     String firstName, String lastName, long createdAt) {
        public String fullName() {
            return firstName + " " + lastName;
        }
    }
}
