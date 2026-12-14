package com.example.rankisa.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.JdbcUserDetailsManager;
import org.springframework.security.provisioning.UserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Configuration
public class SecurityConfiguration {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/", "/login", "/register", "/forgot-password", "/reset-password", "/pricing", "/pricing/**", "/certificates/**", "/credentials/**", "/sitemap.xml", "/robots.txt", "/styles.css", "/theme.js", "/password-toggle.js", "/simulation-admin.js", "/attempts-admin.js", "/exam.js", "/credential-share.js", "/account.css", "/admin.css", "/rankisa_logo.svg", "/rankisa_logo_dark.svg", "/favicon.svg", "/favicon.ico").permitAll()
                        .requestMatchers("/payment/payu/success", "/payment/payu/failure").permitAll()
                        .requestMatchers("/admin", "/admin/**").hasRole("ADMIN")
                        .requestMatchers("/dashboard").hasRole("USER")
                        .requestMatchers("/practice/**").hasRole("USER")
                        .anyRequest().hasRole("USER"))
                .csrf(csrf -> csrf.ignoringRequestMatchers("/payment/payu/success", "/payment/payu/failure"))
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .successHandler((request, response, authentication) -> {
                            boolean isAdmin = authentication.getAuthorities().stream()
                                    .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
                            response.sendRedirect(isAdmin ? "/admin" : "/dashboard");
                        })
                        .failureUrl("/login?error")
                        .permitAll())
                .logout(logout -> logout
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true))
                .build();
    }

    @Bean
    public UserDetailsManager userDetailsManager(DataSource dataSource) {
        return new JdbcUserDetailsManager(dataSource);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CommandLineRunner provisionInitialAdmin(
            UserDetailsManager userDetailsManager,
            PasswordEncoder passwordEncoder,
            JdbcTemplate jdbcTemplate,
            @Value("${rankisa.admin.email:}") String adminEmail,
            @Value("${rankisa.admin.password:}") String adminPassword) {
        return args -> {
            if (adminEmail.isBlank() && adminPassword.isBlank()) {
                return;
            }
            if (adminEmail.isBlank() || adminPassword.isBlank()) {
                throw new IllegalStateException("Set both RANKISA_ADMIN_EMAIL and RANKISA_ADMIN_PASSWORD to provision an admin account.");
            }

            String normalizedEmail = adminEmail.trim().toLowerCase(Locale.ROOT);
            int passwordBytes = adminPassword.getBytes(StandardCharsets.UTF_8).length;
            int passwordCharacters = adminPassword.codePointCount(0, adminPassword.length());
            if (!normalizedEmail.matches("^[^\\s@]+@rankisa\\.in$") || passwordCharacters < 7 || passwordBytes > 72) {
                throw new IllegalStateException("The configured admin account must use a @rankisa.in email and a password of at least 7 characters and no more than 72 UTF-8 bytes.");
            }

            if (userDetailsManager.userExists(normalizedEmail)) {
                UserDetails existingUser = userDetailsManager.loadUserByUsername(normalizedEmail);
                boolean alreadyAdmin = existingUser.getAuthorities().stream()
                        .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
                if (!alreadyAdmin) {
                    throw new IllegalStateException("The configured admin email already belongs to a non-admin account.");
                }
                if (!passwordEncoder.matches(adminPassword, existingUser.getPassword())) {
                    userDetailsManager.updateUser(User.withUserDetails(existingUser)
                            .password(passwordEncoder.encode(adminPassword))
                            .build());
                }
                return;
            }

            UserDetails admin = User.withUsername(normalizedEmail)
                    .password(passwordEncoder.encode(adminPassword))
                    .authorities("ROLE_ADMIN")
                    .build();
            userDetailsManager.createUser(admin);
            jdbcTemplate.update("UPDATE users SET account_type = 'INTERNAL' WHERE username = ?", normalizedEmail);
        };
    }

    @Bean
    public CommandLineRunner provisionTestLearner(
            UserDetailsManager userDetailsManager,
            PasswordEncoder passwordEncoder,
            JdbcTemplate jdbcTemplate,
            @Value("${rankisa.test-user.email:}") String testUserEmail,
            @Value("${rankisa.test-user.password:}") String testUserPassword,
            @Value("${rankisa.test-user.previous-email:}") String previousTestUserEmail) {
        return args -> {
            if (testUserEmail.isBlank() && testUserPassword.isBlank()) {
                return;
            }
            if (testUserEmail.isBlank() || testUserPassword.isBlank()) {
                throw new IllegalStateException("Set both RANKISA_TEST_USER_EMAIL and RANKISA_TEST_USER_PASSWORD to provision the test learner.");
            }

            String normalizedEmail = testUserEmail.trim().toLowerCase(Locale.ROOT);
            int passwordBytes = testUserPassword.getBytes(StandardCharsets.UTF_8).length;
            if (!normalizedEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
                    || normalizedEmail.length() > 254 || passwordBytes < 10 || passwordBytes > 72) {
                throw new IllegalStateException("The test learner must use a valid email and a password between 10 and 72 UTF-8 bytes.");
            }

            if (userDetailsManager.userExists(normalizedEmail)) {
                UserDetails existingUser = userDetailsManager.loadUserByUsername(normalizedEmail);
                boolean isUser = existingUser.getAuthorities().stream()
                        .anyMatch(authority -> "ROLE_USER".equals(authority.getAuthority()));
                boolean isAdmin = existingUser.getAuthorities().stream()
                        .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
                if (!isUser || isAdmin) {
                    throw new IllegalStateException("The configured test learner email already belongs to a non-learner account.");
                }
                if (!passwordEncoder.matches(testUserPassword, existingUser.getPassword())) {
                    userDetailsManager.updateUser(User.withUserDetails(existingUser)
                            .password(passwordEncoder.encode(testUserPassword))
                            .build());
                }
                jdbcTemplate.update("UPDATE users SET account_type = 'INTERNAL' WHERE username = ?",
                        normalizedEmail);
                return;
            }

            String previousEmail = previousTestUserEmail.trim().toLowerCase(Locale.ROOT);
            if (!previousEmail.isBlank() && !previousEmail.equals(normalizedEmail)
                    && userDetailsManager.userExists(previousEmail)) {
                UserDetails previousUser = userDetailsManager.loadUserByUsername(previousEmail);
                boolean previousIsUser = previousUser.getAuthorities().stream()
                        .anyMatch(authority -> "ROLE_USER".equals(authority.getAuthority()));
                boolean previousIsAdmin = previousUser.getAuthorities().stream()
                        .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
                if (!previousIsUser || previousIsAdmin) {
                    throw new IllegalStateException("The previous test learner email belongs to a non-learner account.");
                }
                userDetailsManager.deleteUser(previousEmail);
            }

            UserDetails testUser = User.withUsername(normalizedEmail)
                    .password(passwordEncoder.encode(testUserPassword))
                    .authorities("ROLE_USER")
                    .build();
            userDetailsManager.createUser(testUser);
            jdbcTemplate.update("UPDATE users SET account_type = 'INTERNAL' WHERE username = ?", normalizedEmail);
        };
    }
}
