package com.example.rankisa.payment;

public record Payment(long id, String transactionId, String username, String examCode, int amountRupees,
                      String provider, String status, String gatewayPaymentId, String failureReason,
                      long createdAt, long updatedAt, Long invoiceEmailSentAt) {
    public boolean pending() {
        return "PENDING".equals(status);
    }

    public boolean paid() {
        return "PAID".equals(status);
    }
}
