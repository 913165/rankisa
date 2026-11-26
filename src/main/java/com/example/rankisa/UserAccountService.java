package com.example.rankisa;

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

    public boolean register(String email, String password) {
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
            jdbcTemplate.update("UPDATE users SET account_type = ? WHERE username = ?",
                    accountTypeFor(normalizedEmail), normalizedEmail);
            return true;
        } catch (DuplicateKeyException exception) {
            return false;
        }
    }

    private String accountTypeFor(String email) {
        return email.endsWith("@rankisa.in") ? "INTERNAL" : "EXTERNAL";
    }
}
