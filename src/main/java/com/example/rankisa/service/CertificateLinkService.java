package com.example.rankisa.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.OptionalLong;
import java.util.regex.Pattern;

@Service
public class CertificateLinkService {
    private static final Pattern TOKEN_PATTERN = Pattern.compile("[A-Za-z0-9_-]{43}");
    private final JdbcTemplate jdbcTemplate;
    private final SecureRandom secureRandom = new SecureRandom();

    public CertificateLinkService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public String issue(long simulationId) {
        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        jdbcTemplate.update("INSERT INTO certificate_download_links (token_hash, simulation_id, created_at) "
                        + "VALUES (?, ?, ?)",
                hash(token), simulationId, System.currentTimeMillis());
        return token;
    }

    public OptionalLong findSimulationId(String token) {
        if (token == null || !TOKEN_PATTERN.matcher(token).matches()) {
            return OptionalLong.empty();
        }
        List<Long> matches = jdbcTemplate.query(
                "SELECT simulation_id FROM certificate_download_links WHERE token_hash = ?",
                (rs, row) -> rs.getLong(1), hash(token));
        return matches.isEmpty() ? OptionalLong.empty() : OptionalLong.of(matches.get(0));
    }

    public void revoke(String token) {
        if (token != null && TOKEN_PATTERN.matcher(token).matches()) {
            jdbcTemplate.update("DELETE FROM certificate_download_links WHERE token_hash = ?", hash(token));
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
}
