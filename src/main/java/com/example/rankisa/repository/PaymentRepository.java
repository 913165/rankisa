package com.example.rankisa.repository;

import com.example.rankisa.payment.Payment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class PaymentRepository {
    private final JdbcTemplate jdbcTemplate;

    public PaymentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void create(String transactionId, String username, String examCode, int amountRupees,
                       String provider, long now) {
        jdbcTemplate.update(
                "INSERT INTO payments (transaction_id, username, exam_code, amount_rupees, provider, status, "
                        + "created_at, updated_at) VALUES (?, ?, ?, ?, ?, 'PENDING', ?, ?)",
                transactionId, username, examCode, amountRupees, provider, now, now);
    }

    public Optional<Payment> findByTransactionId(String transactionId) {
        List<Payment> rows = jdbcTemplate.query(
                "SELECT id, transaction_id, username, exam_code, amount_rupees, provider, status, "
                        + "gateway_payment_id, failure_reason, created_at, updated_at, invoice_email_sent_at "
                        + "FROM payments WHERE transaction_id = ?",
                (resultSet, rowNumber) -> new Payment(
                        resultSet.getLong("id"),
                        resultSet.getString("transaction_id"),
                        resultSet.getString("username"),
                        resultSet.getString("exam_code"),
                        resultSet.getInt("amount_rupees"),
                        resultSet.getString("provider"),
                        resultSet.getString("status"),
                        resultSet.getString("gateway_payment_id"),
                        resultSet.getString("failure_reason"),
                        resultSet.getLong("created_at"),
                        resultSet.getLong("updated_at"),
                        (Long) resultSet.getObject("invoice_email_sent_at")),
                transactionId);
        return rows.stream().findFirst();
    }

    public Optional<Payment> findPending(String username, String examCode) {
        List<Payment> rows = jdbcTemplate.query(
                "SELECT id, transaction_id, username, exam_code, amount_rupees, provider, status, "
                        + "gateway_payment_id, failure_reason, created_at, updated_at, invoice_email_sent_at "
                        + "FROM payments WHERE username = ? AND exam_code = ? AND status = 'PENDING' "
                        + "ORDER BY created_at DESC, id DESC FETCH FIRST 1 ROW ONLY",
                (resultSet, rowNumber) -> new Payment(
                        resultSet.getLong("id"),
                        resultSet.getString("transaction_id"),
                        resultSet.getString("username"),
                        resultSet.getString("exam_code"),
                        resultSet.getInt("amount_rupees"),
                        resultSet.getString("provider"),
                        resultSet.getString("status"),
                        resultSet.getString("gateway_payment_id"),
                        resultSet.getString("failure_reason"),
                        resultSet.getLong("created_at"),
                        resultSet.getLong("updated_at"),
                        (Long) resultSet.getObject("invoice_email_sent_at")),
                username, examCode);
        return rows.stream().findFirst();
    }

    public Optional<Payment> findLatestPaid(String username, String examCode) {
        List<Payment> rows = jdbcTemplate.query(
                "SELECT id, transaction_id, username, exam_code, amount_rupees, provider, status, "
                        + "gateway_payment_id, failure_reason, created_at, updated_at, invoice_email_sent_at "
                        + "FROM payments WHERE username = ? AND exam_code = ? AND status = 'PAID' "
                        + "ORDER BY updated_at DESC, id DESC FETCH FIRST 1 ROW ONLY",
                (resultSet, rowNumber) -> new Payment(
                        resultSet.getLong("id"),
                        resultSet.getString("transaction_id"),
                        resultSet.getString("username"),
                        resultSet.getString("exam_code"),
                        resultSet.getInt("amount_rupees"),
                        resultSet.getString("provider"),
                        resultSet.getString("status"),
                        resultSet.getString("gateway_payment_id"),
                        resultSet.getString("failure_reason"),
                        resultSet.getLong("created_at"),
                        resultSet.getLong("updated_at"),
                        (Long) resultSet.getObject("invoice_email_sent_at")),
                username, examCode);
        return rows.stream().findFirst();
    }

    public int markInvoiceEmailSent(String transactionId, long sentAt) {
        return jdbcTemplate.update(
                "UPDATE payments SET invoice_email_sent_at = ? "
                        + "WHERE transaction_id = ? AND status = 'PAID' AND invoice_email_sent_at IS NULL",
                sentAt, transactionId);
    }

    public void rememberGatewayOrder(String transactionId, String orderId, long now) {
        int updated = jdbcTemplate.update(
                "UPDATE payments SET gateway_payment_id = ?, updated_at = ? "
                        + "WHERE transaction_id = ? AND status = 'PENDING' "
                        + "AND (gateway_payment_id IS NULL OR gateway_payment_id = ?)",
                orderId, now, transactionId, orderId);
        if (updated != 1) {
            throw new IllegalStateException("The checkout could not be started.");
        }
    }

    public int markPaid(String transactionId, String gatewayPaymentId, long now) {
        return jdbcTemplate.update(
                "UPDATE payments SET status = 'PAID', gateway_payment_id = ?, failure_reason = NULL, updated_at = ? "
                        + "WHERE transaction_id = ? AND status = 'PENDING'",
                gatewayPaymentId, now, transactionId);
    }

    public int markFailed(String transactionId, String failureReason, long now) {
        return jdbcTemplate.update(
                "UPDATE payments SET status = 'FAILED', failure_reason = ?, updated_at = ? "
                        + "WHERE transaction_id = ? AND status = 'PENDING'",
                failureReason, now, transactionId);
    }
}
