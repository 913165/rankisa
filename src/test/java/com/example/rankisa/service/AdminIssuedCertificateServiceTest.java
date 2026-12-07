package com.example.rankisa.service;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AdminIssuedCertificateServiceTest {
    @Test
    void issuesUniqueCertificateIdsAndSecureTokens() {
        JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
        AdminIssuedCertificateService service = new AdminIssuedCertificateService(jdbcTemplate);

        var first = service.issue("CAA", "learner@example.com", "Taylor", "Example");
        var second = service.issue("CAA", "learner@example.com", "Taylor", "Example");

        assertTrue(first.token().matches("[A-Za-z0-9_-]{43}"));
        assertNotEquals(first.token(), second.token());
        assertTrue(first.certificateId().matches("RKS-CAA-[A-F0-9]{32}"));
        assertNotEquals(first.certificateId(), second.certificateId());
        assertEquals("Taylor Example", first.fullName());
        verify(jdbcTemplate, org.mockito.Mockito.times(2)).update(
                startsWith("INSERT INTO admin_issued_certificates"), any(Object[].class));

        service.revoke(first.token());
        verify(jdbcTemplate).update(
                org.mockito.ArgumentMatchers.eq("DELETE FROM admin_issued_certificates WHERE token_hash = ?"),
                any(Object[].class));
        service.revoke("invalid-token");
        assertFalse(service.findByToken("invalid-token").isPresent());
    }
}
