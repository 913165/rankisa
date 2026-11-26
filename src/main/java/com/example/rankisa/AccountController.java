package com.example.rankisa;

import jakarta.servlet.http.HttpSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Controller
public class AccountController {
    private static final String EMAIL_PATTERN = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";
    private final UserAccountService userAccountService;
    private final JdbcTemplate jdbcTemplate;
    private final ExamSimulationService simulationService;

    public AccountController(UserAccountService userAccountService, JdbcTemplate jdbcTemplate,
                             ExamSimulationService simulationService) {
        this.userAccountService = userAccountService;
        this.jdbcTemplate = jdbcTemplate;
        this.simulationService = simulationService;
    }

    @GetMapping("/login")
    public String login(Authentication authentication) {
        if (authentication == null) {
            return "login";
        }
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()))
                ? "redirect:/admin" : "redirect:/dashboard";
    }

    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String email,
                           @RequestParam String password,
                           @RequestParam String confirmPassword,
                           Model model) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (!normalizedEmail.matches(EMAIL_PATTERN) || normalizedEmail.length() > 254) {
            model.addAttribute("error", "Enter a valid email address.");
            model.addAttribute("email", email);
            return "register";
        }
        int passwordBytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (passwordBytes < 10 || passwordBytes > 72) {
            model.addAttribute("error", "Use a password between 10 and 72 UTF-8 bytes.");
            model.addAttribute("email", email);
            return "register";
        }
        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "The passwords do not match.");
            model.addAttribute("email", email);
            return "register";
        }
        if (!userAccountService.register(normalizedEmail, password)) {
            model.addAttribute("error", "An account with that email already exists.");
            model.addAttribute("email", email);
            return "register";
        }
        return "redirect:/login?registered";
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, HttpSession session, Model model) {
        model.addAttribute("email", authentication.getName());
        model.addAttribute("examInProgress", session.getAttribute("professionalAiExam") != null);
        model.addAttribute("examSubmitted", session.getAttribute("professionalAiExamResult") != null);
        String accountType = jdbcTemplate.queryForObject(
                "SELECT account_type FROM users WHERE username = ?", String.class,
                authentication.getName().toLowerCase(Locale.ROOT));
        model.addAttribute("internalAccount", "INTERNAL".equals(accountType));
        model.addAttribute("simulation", simulationService.latestForLearner(authentication.getName()).orElse(null));
        return "dashboard";
    }
}
