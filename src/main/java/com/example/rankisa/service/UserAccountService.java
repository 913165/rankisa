package com.example.rankisa.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.UserDetailsManager;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class UserAccountService {
    private final UserDetailsManager userDetailsManager;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    public UserAccountService(UserDetailsManager userDetailsManager, PasswordEncoder passwordEncoder,
                              JdbcTemplate jdbcTemplate) {
        this.userDetailsManager = userDetailsManager;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
    }

    public boolean register(String firstName, String lastName, String email, String password) {
        String normalizedFirstName = normalizeName(firstName, "First name");
        String normalizedLastName = normalizeName(lastName, "Last name");
        int passwordBytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (passwordBytes < 10 || passwordBytes > 72) {
            throw new IllegalArgumentException("Password must be between 10 and 72 UTF-8 bytes.");
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (userDetailsManager.userExists(normalizedEmail)) {
            return false;
        }

        UserDetails user = User.withUsername(normalizedEmail)
                .password(passwordEncoder.encode(password))
                .authorities("ROLE_USER")
                .build();
        try {
            userDetailsManager.createUser(user);
            jdbcTemplate.update("UPDATE users SET account_type = ?, first_name = ?, last_name = ? WHERE username = ?",
                    accountTypeFor(normalizedEmail), normalizedFirstName, normalizedLastName, normalizedEmail);
            return true;
        } catch (DuplicateKeyException exception) {
            return false;
        }
    }

    public String fullName(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        Profile profile = profile(normalizedEmail);
        String fullName = (profile.firstName() + " " + profile.lastName()).trim();
        return fullName.isBlank() ? emailUsername(normalizedEmail) : fullName;
    }

    public Profile profile(String email) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        return jdbcTemplate.queryForObject(
                "SELECT first_name, last_name FROM users WHERE username = ?",
                (resultSet, rowNumber) -> new Profile(
                        resultSet.getString("first_name"), resultSet.getString("last_name")),
                normalizedEmail);
    }

    public void updateName(String email, String firstName, String lastName) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        String normalizedFirstName = normalizeName(firstName, "First name");
        String normalizedLastName = normalizeName(lastName, "Last name");
        jdbcTemplate.update("UPDATE users SET first_name = ?, last_name = ? WHERE username = ?",
                normalizedFirstName, normalizedLastName, normalizedEmail);
    }

    private static String emailUsername(String email) {
        int separator = email.indexOf('@');
        return email.substring(0, separator < 0 ? email.length() : separator);
    }

    private String normalizeName(String name, String label) {
        String normalizedName = name == null ? "" : name.trim();
        if (normalizedName.isBlank() || normalizedName.length() > 80) {
            throw new IllegalArgumentException(label + " must contain between 1 and 80 characters.");
        }
        return normalizedName;
    }

    private String accountTypeFor(String email) {
        return email.endsWith("@rankisa.in") ? "INTERNAL" : "EXTERNAL";
    }

    public record Profile(String firstName, String lastName) {
    }
}
