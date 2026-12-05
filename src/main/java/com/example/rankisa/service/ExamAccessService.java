package com.example.rankisa.service;

import com.example.rankisa.catalog.CertificationCatalog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class ExamAccessService {
    private final JdbcTemplate jdbcTemplate;
    private final CertificationCatalog catalog;

    public ExamAccessService(JdbcTemplate jdbcTemplate, CertificationCatalog catalog) {
        this.jdbcTemplate = jdbcTemplate;
        this.catalog = catalog;
    }

    public int feeRupees(String examCode) {
        return catalog.require(examCode).feeRupees();
    }

    public boolean hasAccess(String username, String examCode) {
        String normalizedExam = catalog.require(examCode).code();
        Integer paid = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_access WHERE username = ? AND exam_code = ? AND status = 'PAID'",
                Integer.class, normalizeUsername(username), normalizedExam);
        return paid != null && paid > 0;
    }

    public AccessQuote quote(String username, String examCode) {
        String normalizedExam = catalog.require(examCode).code();
        int feeRupees = catalog.require(normalizedExam).feeRupees();
        String normalized = normalizeUsername(username);
        List<AccessQuote> rows = jdbcTemplate.query(
                "SELECT status, discount_code, discount_percent, amount_due FROM exam_access WHERE username = ? AND exam_code = ?",
                (resultSet, rowNumber) -> {
                    String status = resultSet.getString("status");
                    return new AccessQuote(
                            "PAID".equals(status),
                            feeRupees,
                            resultSet.getInt("amount_due"),
                            resultSet.getString("discount_code"),
                            resultSet.getObject("discount_percent", Integer.class));
                },
                normalized, normalizedExam);
        if (rows.isEmpty()) {
            return new AccessQuote(false, feeRupees, feeRupees, null, null);
        }
        AccessQuote stored = rows.getFirst();
        if (stored.unlocked()) {
            return stored;
        }
        int amountDue = stored.discountPercent() == null
                ? feeRupees
                : feeRupees * (100 - stored.discountPercent()) / 100;
        return new AccessQuote(false, feeRupees, amountDue, stored.discountCode(), stored.discountPercent());
    }

    @Transactional
    public AccessQuote applyCode(String username, String examCode, String rawCode) {
        String normalizedExam = catalog.require(examCode).code();
        String normalized = normalizeUsername(username);
        if (hasAccess(normalized, normalizedExam)) {
            throw new IllegalArgumentException("This account already has access to the exam.");
        }
        String code = normalizeCode(rawCode);
        DiscountCode discount = findCode(code)
                .filter(DiscountCode::active)
                .filter(existing -> existing.maxRedemptions() == null || existing.redemptionCount() < existing.maxRedemptions())
                .orElseThrow(() -> new IllegalArgumentException("That discount code is not valid."));

        int feeRupees = catalog.require(normalizedExam).feeRupees();
        int amountDue = feeRupees * (100 - discount.discountPercent()) / 100;
        long now = System.currentTimeMillis();
        if (amountDue == 0) {
            claimRedemption(code);
            saveAccess(normalized, normalizedExam, "PAID", code, discount.discountPercent(), 0, now, now);
            return quote(normalized, normalizedExam);
        }
        saveAccess(normalized, normalizedExam, "PENDING", code, discount.discountPercent(), amountDue, now, null);
        return quote(normalized, normalizedExam);
    }

    @Transactional
    public AccessQuote preparePayment(String username, String examCode) {
        String normalizedExam = catalog.require(examCode).code();
        String normalized = normalizeUsername(username);
        if (hasAccess(normalized, normalizedExam)) {
            throw new IllegalArgumentException("This account already has access to the exam.");
        }
        AccessQuote current = quote(normalized, normalizedExam);
        if (current.amountDue() <= 0) {
            throw new IllegalArgumentException("No payment is due for this certification.");
        }
        saveAccess(normalized, normalizedExam, "PENDING", current.discountCode(), current.discountPercent(),
                current.amountDue(), System.currentTimeMillis(), null);
        return quote(normalized, normalizedExam);
    }

    @Transactional
    public void completePayment(String username, String examCode, int amountRupees) {
        String normalizedExam = catalog.require(examCode).code();
        String normalized = normalizeUsername(username);
        AccessQuote current = quote(normalized, normalizedExam);
        if (current.unlocked()) {
            return;
        }
        if (current.amountDue() != amountRupees) {
            throw new IllegalArgumentException("The payment amount does not match the amount due.");
        }
        if (current.discountCode() != null) {
            claimRedemption(current.discountCode());
        }
        int updated = jdbcTemplate.update(
                "UPDATE exam_access SET status = 'PAID', paid_at = ? "
                        + "WHERE username = ? AND exam_code = ? AND status = 'PENDING' AND amount_due = ?",
                System.currentTimeMillis(), normalized, normalizedExam, amountRupees);
        if (updated != 1) {
            throw new IllegalStateException("The exam access could not be activated for this payment.");
        }
    }

    public List<DiscountCode> discountCodes() {
        return jdbcTemplate.query(
                "SELECT code, discount_percent, max_redemptions, redemption_count, active, created_at "
                        + "FROM discount_codes ORDER BY created_at DESC, code",
                (resultSet, rowNumber) -> new DiscountCode(
                        resultSet.getString("code"),
                        resultSet.getInt("discount_percent"),
                        resultSet.getObject("max_redemptions", Integer.class),
                        resultSet.getInt("redemption_count"),
                        resultSet.getBoolean("active"),
                        resultSet.getLong("created_at")));
    }

    @Transactional
    public void createDiscountCode(String rawCode, int discountPercent, Integer maxRedemptions) {
        String code = normalizeCode(rawCode);
        if (discountPercent < 1 || discountPercent > 100) {
            throw new IllegalArgumentException("Discount percent must be between 1 and 100.");
        }
        if (maxRedemptions != null && maxRedemptions < 1) {
            throw new IllegalArgumentException("Maximum redemptions must be at least 1.");
        }
        if (findCode(code).isPresent()) {
            throw new IllegalArgumentException("That discount code already exists.");
        }
        jdbcTemplate.update(
                "INSERT INTO discount_codes (code, discount_percent, max_redemptions, redemption_count, active, created_at) "
                        + "VALUES (?, ?, ?, 0, TRUE, ?)",
                code, discountPercent, maxRedemptions, System.currentTimeMillis());
    }

    @Transactional
    public void setDiscountCodeActive(String rawCode, boolean active) {
        String code = normalizeCode(rawCode);
        int updated = jdbcTemplate.update("UPDATE discount_codes SET active = ? WHERE code = ?", active, code);
        if (updated != 1) {
            throw new IllegalArgumentException("That discount code does not exist.");
        }
    }

    private void claimRedemption(String code) {
        int claimed = jdbcTemplate.update(
                "UPDATE discount_codes SET redemption_count = redemption_count + 1 "
                        + "WHERE code = ? AND active = TRUE AND (max_redemptions IS NULL OR redemption_count < max_redemptions)",
                code);
        if (claimed != 1) {
            throw new IllegalArgumentException("That discount code is no longer available.");
        }
    }

    private void saveAccess(String username, String examCode, String status, String discountCode, Integer discountPercent,
                            int amountDue, long createdAt, Long paidAt) {
        jdbcTemplate.update(
                "INSERT INTO exam_access (username, exam_code, status, discount_code, discount_percent, amount_due, created_at, paid_at) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
                        + "ON CONFLICT (username, exam_code) DO UPDATE SET status = EXCLUDED.status, discount_code = EXCLUDED.discount_code, "
                        + "discount_percent = EXCLUDED.discount_percent, amount_due = EXCLUDED.amount_due, paid_at = EXCLUDED.paid_at",
                username, examCode, status, discountCode, discountPercent, amountDue, createdAt, paidAt);
    }

    private Optional<DiscountCode> findCode(String code) {
        List<DiscountCode> codes = jdbcTemplate.query(
                "SELECT code, discount_percent, max_redemptions, redemption_count, active, created_at "
                        + "FROM discount_codes WHERE code = ?",
                (resultSet, rowNumber) -> new DiscountCode(
                        resultSet.getString("code"),
                        resultSet.getInt("discount_percent"),
                        resultSet.getObject("max_redemptions", Integer.class),
                        resultSet.getInt("redemption_count"),
                        resultSet.getBoolean("active"),
                        resultSet.getLong("created_at")),
                code);
        return codes.stream().findFirst();
    }

    private static String normalizeUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    static String normalizeCode(String rawCode) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase(Locale.ROOT).replace(" ", "");
        if (!code.matches("^[A-Z0-9][A-Z0-9-]{2,39}$")) {
            throw new IllegalArgumentException("Enter a discount code using letters, numbers, and hyphens.");
        }
        return code;
    }

    public record AccessQuote(boolean unlocked, int feeRupees, int amountDue,
                              String discountCode, Integer discountPercent) {}

    public record DiscountCode(String code, int discountPercent, Integer maxRedemptions, int redemptionCount,
                               boolean active, long createdAt) {}
}
