package com.example.rankisa;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private final JdbcTemplate jdbcTemplate;
    private final ExamSimulationService simulationService;

    public AdminController(JdbcTemplate jdbcTemplate, ExamSimulationService simulationService) {
        this.jdbcTemplate = jdbcTemplate;
        this.simulationService = simulationService;
    }

    @GetMapping
    public String dashboard(Model model) {
        model.addAttribute("userCount", jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users u JOIN authorities a ON u.username = a.username WHERE a.authority = 'ROLE_USER'",
                Integer.class));
        model.addAttribute("adminCount", jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users u JOIN authorities a ON u.username = a.username WHERE a.authority = 'ROLE_ADMIN'",
                Integer.class));
        model.addAttribute("activeSection", "dashboard");
        return "admin";
    }

    @GetMapping("/users")
    public String users(Model model) {
        List<AdminUser> users = jdbcTemplate.query(
                "SELECT u.username, u.enabled, u.account_type, a.authority, s.id AS simulation_id, "
                        + "s.status AS simulation_status FROM users u JOIN authorities a ON u.username = a.username "
                        + "LEFT JOIN exam_simulations s ON s.id = (SELECT MAX(s2.id) FROM exam_simulations s2 "
                        + "WHERE s2.username = u.username) ORDER BY u.username",
                (resultSet, rowNumber) -> new AdminUser(
                        resultSet.getString("username"),
                        resultSet.getBoolean("enabled"),
                        resultSet.getString("authority").replace("ROLE_", ""),
                        resultSet.getString("account_type"),
                        resultSet.getObject("simulation_id", Long.class),
                        resultSet.getString("simulation_status")));
        model.addAttribute("users", users);
        model.addAttribute("activeSection", "users");
        return "admin-users";
    }

    @PostMapping("/users/account-types")
    @Transactional
    public String updateAccountTypes(@ModelAttribute AccountTypeForm form) {
        if (form.getUsers() == null || form.getUsers().isEmpty()) {
            return "redirect:/admin/users";
        }
        for (AccountTypeRow row : form.getUsers()) {
            if (row.getEmail() == null || row.getEmail().isBlank() || row.getAccountType() == null
                    || !row.getAccountType().matches("INTERNAL|EXTERNAL")) {
                throw new IllegalArgumentException("Every account must have a valid INTERNAL or EXTERNAL account type.");
            }
            int updated = jdbcTemplate.update("UPDATE users SET account_type = ? WHERE username = ?",
                    row.getAccountType(), row.getEmail().trim().toLowerCase(java.util.Locale.ROOT));
            if (updated != 1) {
                throw new IllegalArgumentException("An account in the submitted list no longer exists. Reload the page and try again.");
            }
        }
        return "redirect:/admin/users?saved";
    }

    @PostMapping("/simulations/generate")
    public String generateSimulation(@RequestParam String learnerEmail, @RequestParam int simulationPercent) {
        simulationService.generate(learnerEmail, simulationPercent);
        return "redirect:/admin/users?simulationGenerated";
    }

    @GetMapping("/simulations/{id}/result")
    public String simulationResult(@PathVariable long id, Model model) {
        ExamSimulationService.ExamSimulation simulation = simulationService.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Exam result not found."));
        if (!"COMPLETED".equals(simulation.status())) {
            throw new IllegalStateException("The learner has not submitted this exam yet.");
        }
        ExamSimulationService.Snapshot snapshot = simulationService.snapshot(simulation);
        model.addAttribute("simulation", simulation);
        model.addAttribute("result", simulationService.result(simulation));
        model.addAttribute("questions", snapshot.questions());
        model.addAttribute("selectedAnswers", snapshot.answers());
        return "admin-exam-result";
    }

    public record AdminUser(String email, boolean enabled, String role, String accountType,
                            Long simulationId, String simulationStatus) {}

    public static class AccountTypeForm {
        private List<AccountTypeRow> users = new ArrayList<>();

        public List<AccountTypeRow> getUsers() {
            return users;
        }

        public void setUsers(List<AccountTypeRow> users) {
            this.users = users;
        }
    }

    public static class AccountTypeRow {
        private String email;
        private String accountType;

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getAccountType() {
            return accountType;
        }

        public void setAccountType(String accountType) {
            this.accountType = accountType;
        }
    }
}
