package com.example.rankisa.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.UserDetailsManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class PasswordResetService {
    static final long TOKEN_TTL_MILLIS = 60 * 60 * 1000L;

    private final UserDetailsManager userDetailsManager;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final SecureRandom random = new SecureRandom();

    public PasswordResetService(UserDetailsManager userDetailsManager, PasswordEncoder passwordEncoder,
                                JdbcTemplate jdbcTemplate) {
        this.userDetailsManager = userDetailsManager;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
    }

    public String createToken(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (!userDetailsManager.userExists(normalizedEmail)) {
            return null;
        }
        UserDetails user = userDetailsManager.loadUserByUsername(normalizedEmail);
        if (!user.isEnabled()) {
            return null;
        }
        byte[] raw = new byte[32];
        random.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        jdbcTemplate.update("DELETE FROM password_reset_tokens WHERE username = ?", normalizedEmail);
        jdbcTemplate.update(
                "INSERT INTO password_reset_tokens (token_hash, username, expires_at) VALUES (?, ?, ?)",
                sha256(token), normalizedEmail, System.currentTimeMillis() + TOKEN_TTL_MILLIS);
        return token;
    }

    @Transactional
    public boolean resetPassword(String token, String password) {
        if (token == null || token.isBlank()) {
            return false;
        }
        int passwordBytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (passwordBytes < 10 || passwordBytes > 72) {
            throw new IllegalArgumentException("Password must be between 10 and 72 UTF-8 bytes.");
        }
        String tokenHash = sha256(token.trim());
        var rows = jdbcTemplate.query(
                "SELECT username, expires_at FROM password_reset_tokens WHERE token_hash = ?",
                (resultSet, rowNumber) -> new TokenRow(resultSet.getString("username"), resultSet.getLong("expires_at")),
                tokenHash);
        if (rows.isEmpty()) {
            return false;
        }
        TokenRow row = rows.getFirst();
        if (row.expiresAt() <= System.currentTimeMillis() || !userDetailsManager.userExists(row.username())) {
            jdbcTemplate.update("DELETE FROM password_reset_tokens WHERE token_hash = ?", tokenHash);
            return false;
        }
        UserDetails existing = userDetailsManager.loadUserByUsername(row.username());
        userDetailsManager.updateUser(User.withUserDetails(existing)
                .password(passwordEncoder.encode(password))
                .build());
        jdbcTemplate.update("DELETE FROM password_reset_tokens WHERE username = ?", row.username());
        return true;
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }

    private record TokenRow(String username, long expiresAt) {
    }
}
