package com.example.rankisa.service;

import com.example.rankisa.catalog.CertificationCatalog;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
public class ExamAttemptService {
    public static final int DEFAULT_MAX_ATTEMPTS = 2;
    public static final int MAX_CONFIGURABLE_ATTEMPTS = 20;

    private final JdbcTemplate jdbcTemplate;
    private final CertificationCatalog catalog;

    public ExamAttemptService(JdbcTemplate jdbcTemplate, CertificationCatalog catalog) {
        this.jdbcTemplate = jdbcTemplate;
        this.catalog = catalog;
    }

    public AttemptStatus status(String username, String examCode) {
        String normalizedUsername = username.trim().toLowerCase(Locale.ROOT);
        String normalizedExamCode = catalog.require(examCode).code();
        List<AttemptStatus> rows = jdbcTemplate.query(
                "SELECT attempts_used, max_attempts, passed FROM exam_attempts WHERE username = ? AND exam_code = ?",
                (resultSet, rowNumber) -> {
                    int attemptsUsed = resultSet.getInt("attempts_used");
                    int maxAttempts = resultSet.getInt("max_attempts");
                    return new AttemptStatus(attemptsUsed, maxAttempts, maxAttempts - attemptsUsed,
                            resultSet.getBoolean("passed"));
                }, normalizedUsername, normalizedExamCode);
        return rows.isEmpty()
                ? new AttemptStatus(0, DEFAULT_MAX_ATTEMPTS, DEFAULT_MAX_ATTEMPTS, false)
                : rows.getFirst();
    }

    @Transactional
    public AttemptStatus setMaxAttempts(String username, String examCode, int maxAttempts) {
        if (maxAttempts < 1 || maxAttempts > MAX_CONFIGURABLE_ATTEMPTS) {
            throw new IllegalArgumentException(
                    "Allowed attempts must be between 1 and " + MAX_CONFIGURABLE_ATTEMPTS + ".");
        }
        String normalizedUsername = username.trim().toLowerCase(Locale.ROOT);
        String normalizedExamCode = catalog.require(examCode).code();
        jdbcTemplate.update(
                "INSERT INTO exam_attempts (username, exam_code, attempts_used, max_attempts, passed) "
                        + "VALUES (?, ?, 0, ?, FALSE) ON CONFLICT (username, exam_code) DO NOTHING",
                normalizedUsername, normalizedExamCode, maxAttempts);
        int updated = jdbcTemplate.update(
                "UPDATE exam_attempts SET max_attempts = ? WHERE username = ? AND exam_code = ? "
                        + "AND attempts_used <= ?",
                maxAttempts, normalizedUsername, normalizedExamCode, maxAttempts);
        if (updated != 1) {
            throw new IllegalArgumentException("Allowed attempts cannot be lower than attempts already used.");
        }
        return status(normalizedUsername, normalizedExamCode);
    }

    @Transactional
    public AttemptStatus completeAttempt(String username, String examCode, boolean passed) {
        return completeAttempt(username, examCode, passed, -1, -1);
    }

    @Transactional
    public AttemptStatus completeAttempt(String username, String examCode, boolean passed, int score, int total) {
        String normalizedUsername = username.trim().toLowerCase(Locale.ROOT);
        String normalizedExamCode = catalog.require(examCode).code();
        jdbcTemplate.update(
                "INSERT INTO exam_attempts (username, exam_code, attempts_used, max_attempts, passed) "
                        + "VALUES (?, ?, 0, ?, FALSE) "
                        + "ON CONFLICT (username, exam_code) DO NOTHING",
                normalizedUsername, normalizedExamCode, DEFAULT_MAX_ATTEMPTS);
        int updated = jdbcTemplate.update(
                "UPDATE exam_attempts SET attempts_used = attempts_used + 1, passed = passed OR ? "
                        + "WHERE username = ? AND exam_code = ? AND attempts_used < max_attempts AND passed = FALSE",
                passed, normalizedUsername, normalizedExamCode);
        if (updated != 1) {
            throw new IllegalStateException("No exam attempts remain for this certification.");
        }
        if (score >= 0 && total > 0 && score <= total) {
            jdbcTemplate.update(
                    "INSERT INTO exam_attempt_results (username, exam_code, score, total, passed, completed_at) "
                            + "VALUES (?, ?, ?, ?, ?, ?)",
                    normalizedUsername, normalizedExamCode, score, total, passed, System.currentTimeMillis());
        }
        return status(normalizedUsername, normalizedExamCode);
    }

    public List<AttemptResult> results(String username, String examCode) {
        String normalizedUsername = username.trim().toLowerCase(Locale.ROOT);
        String normalizedExamCode = catalog.require(examCode).code();
        return jdbcTemplate.query(
                "SELECT score, total, passed, completed_at FROM exam_attempt_results "
                        + "WHERE username = ? AND exam_code = ? ORDER BY completed_at DESC, id DESC",
                (resultSet, rowNumber) -> new AttemptResult(
                        resultSet.getInt("score"),
                        resultSet.getInt("total"),
                        resultSet.getBoolean("passed"),
                        resultSet.getLong("completed_at")),
                normalizedUsername, normalizedExamCode);
    }

    public record AttemptStatus(int attemptsUsed, int maxAttempts, int attemptsRemaining, boolean passed) {
    }

    public record AttemptResult(int score, int total, boolean passed, long completedAt) {
        private static final DateTimeFormatter COMPLETED_ON =
                DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);

        public int percent() {
            return score * 100 / total;
        }

        public String completedOnLabel() {
            return COMPLETED_ON.format(Instant.ofEpochMilli(completedAt).atZone(ZoneId.of("Asia/Kolkata")));
        }
    }
}
