package com.example.rankisa.service;

import com.example.rankisa.catalog.CertificationCatalog;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class CredentialService {
    public static final int VALID_YEARS = 3;
    public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter ISSUED_ON =
            DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.ENGLISH);

    public static LocalDate expiresOn(LocalDate issuedOn) {
        return issuedOn.plusYears(VALID_YEARS);
    }

    public static String formatDate(LocalDate date) {
        return date.format(ISSUED_ON);
    }
    private static final Pattern CERTIFICATE_ID = Pattern.compile("RKS-[A-Z0-9]{2,12}-[A-Z0-9]{8,32}");

    private final JdbcTemplate jdbcTemplate;
    private final CertificationCatalog catalog;
    private final UserAccountService userAccountService;
    private final String publicBaseUrl;

    public CredentialService(JdbcTemplate jdbcTemplate, CertificationCatalog catalog,
                             UserAccountService userAccountService,
                             @Value("${rankisa.public-base-url:http://localhost:8080}") String publicBaseUrl) {
        this.jdbcTemplate = jdbcTemplate;
        this.catalog = catalog;
        this.userAccountService = userAccountService;
        this.publicBaseUrl = publicBaseUrl.trim().replaceAll("/+$", "");
    }

    public Share share(String username, String examCode) {
        String normalizedUsername = username.trim().toLowerCase(Locale.ROOT);
        String normalizedExamCode = catalog.require(examCode).code();
        Stored stored = loadExamCredential(normalizedUsername, normalizedExamCode).orElse(null);
        if (stored == null) {
            throw new IllegalStateException("This certification has not been passed.");
        }
        if (stored.certificateId() == null) {
            stored = issueExamCredential(normalizedUsername, normalizedExamCode);
        }
        return shareFor(stored.certificateId(), stored.holderName(), catalog.require(normalizedExamCode).title(),
                stored.issuedAt());
    }

    public Optional<PublicCredential> findPublic(String certificateId) {
        if (certificateId == null || !CERTIFICATE_ID.matcher(certificateId).matches()) {
            return Optional.empty();
        }
        List<PublicCredential> examCredentials = jdbcTemplate.query(
                "SELECT certificate_id, exam_code, holder_name, issued_at FROM exam_attempts "
                        + "WHERE certificate_id = ? AND passed = TRUE",
                (resultSet, rowNumber) -> publicCredential(
                        resultSet.getString("certificate_id"),
                        resultSet.getString("holder_name"),
                        resultSet.getString("exam_code"),
                        resultSet.getLong("issued_at")),
                certificateId);
        if (!examCredentials.isEmpty()) {
            return Optional.of(examCredentials.getFirst());
        }
        List<PublicCredential> issuedCredentials = jdbcTemplate.query(
                "SELECT certificate_id, exam_code, first_name, last_name, created_at "
                        + "FROM admin_issued_certificates WHERE certificate_id = ?",
                (resultSet, rowNumber) -> publicCredential(
                        resultSet.getString("certificate_id"),
                        (resultSet.getString("first_name") + " " + resultSet.getString("last_name")).trim(),
                        resultSet.getString("exam_code"),
                        resultSet.getLong("created_at")),
                certificateId);
        return issuedCredentials.stream().findFirst();
    }

    private Optional<Stored> loadExamCredential(String username, String examCode) {
        List<Stored> rows = jdbcTemplate.query(
                "SELECT certificate_id, holder_name, issued_at, passed FROM exam_attempts "
                        + "WHERE username = ? AND exam_code = ?",
                (resultSet, rowNumber) -> new Stored(
                        resultSet.getString("certificate_id"),
                        resultSet.getString("holder_name"),
                        resultSet.getLong("issued_at"),
                        resultSet.getBoolean("passed")),
                username, examCode);
        if (rows.isEmpty() || !rows.getFirst().passed()) {
            return Optional.empty();
        }
        return Optional.of(rows.getFirst());
    }

    private Stored issueExamCredential(String username, String examCode) {
        String holderName = userAccountService.fullName(username);
        long issuedAt = System.currentTimeMillis();
        for (int attempt = 0; attempt < 3; attempt++) {
            String certificateId = "RKS-" + examCode + "-"
                    + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
            try {
                int updated = jdbcTemplate.update(
                        "UPDATE exam_attempts SET certificate_id = ?, issued_at = ?, holder_name = ? "
                                + "WHERE username = ? AND exam_code = ? AND passed = TRUE AND certificate_id IS NULL",
                        certificateId, issuedAt, holderName, username, examCode);
                if (updated == 1) {
                    return new Stored(certificateId, holderName, issuedAt, true);
                }
                return loadExamCredential(username, examCode)
                        .orElseThrow(() -> new IllegalStateException("This certification has not been passed."));
            } catch (DuplicateKeyException ignored) {
                // Try another certificate ID.
            }
        }
        throw new IllegalStateException("The credential could not be issued.");
    }

    private PublicCredential publicCredential(String certificateId, String holderName, String examCode, long issuedAt) {
        return new PublicCredential(certificateId, holderName, catalog.require(examCode).title(), issuedAt);
    }

    private Share shareFor(String certificateId, String holderName, String certificationTitle, long issuedAt) {
        String publicUrl = publicBaseUrl + "/credentials/" + certificateId;
        LocalDate issuedOn = Instant.ofEpochMilli(issuedAt).atZone(ZONE).toLocalDate();
        LocalDate expiresOn = expiresOn(issuedOn);
        String linkedInUrl = UriComponentsBuilder.fromUriString("https://www.linkedin.com/profile/add")
                .queryParam("startTask", "CERTIFICATION_NAME")
                .queryParam("name", certificationTitle)
                .queryParam("organizationName", "RANKISA")
                .queryParam("issueYear", issuedOn.getYear())
                .queryParam("issueMonth", issuedOn.getMonthValue())
                .queryParam("expirationYear", expiresOn.getYear())
                .queryParam("expirationMonth", expiresOn.getMonthValue())
                .queryParam("certId", certificateId)
                .queryParam("certUrl", publicUrl)
                .build()
                .encode()
                .toUriString();
        return new Share(certificateId, holderName, issuedOn, expiresOn, publicUrl, linkedInUrl);
    }

    private record Stored(String certificateId, String holderName, long issuedAt, boolean passed) {
    }

    public record Share(String certificateId, String holderName, LocalDate issuedOn, LocalDate expiresOn,
                        String publicUrl, String linkedInUrl) {
        public String expiresOnLabel() {
            return formatDate(expiresOn);
        }
    }

    public record PublicCredential(String certificateId, String holderName, String certificationTitle,
                                   long issuedAt) {
        public String issuedOnLabel() {
            return formatDate(Instant.ofEpochMilli(issuedAt).atZone(ZONE).toLocalDate());
        }

        public LocalDate expiresOn() {
            return CredentialService.expiresOn(Instant.ofEpochMilli(issuedAt).atZone(ZONE).toLocalDate());
        }

        public String expiresOnLabel() {
            return formatDate(expiresOn());
        }

        public boolean expired() {
            return LocalDate.now(ZONE).isAfter(expiresOn());
        }
    }
}
