package com.example.rankisa.controller;

import com.example.rankisa.catalog.CertificationCatalog;
import com.example.rankisa.service.CertificateLinkService;
import com.example.rankisa.service.EmailService;
import com.example.rankisa.service.ExamAccessService;
import com.example.rankisa.service.ExamAttemptService;
import com.example.rankisa.service.ExamSimulationService;
import com.example.rankisa.service.UserAccountService;
import org.springframework.mail.MailException;
import org.springframework.beans.factory.annotation.Value;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private final JdbcTemplate jdbcTemplate;
    private final ExamSimulationService simulationService;
    private final ExamAccessService examAccessService;
    private final ExamAttemptService examAttemptService;
    private final EmailService emailService;
    private final UserAccountService userAccountService;
    private final CertificateLinkService certificateLinkService;
    private final CertificationCatalog certificationCatalog;
    private final String publicBaseUrl;

    public AdminController(JdbcTemplate jdbcTemplate, ExamSimulationService simulationService,
                           ExamAccessService examAccessService, ExamAttemptService examAttemptService,
                           EmailService emailService,
                           UserAccountService userAccountService,
                           CertificateLinkService certificateLinkService,
                           CertificationCatalog certificationCatalog,
                           @Value("${rankisa.public-base-url:http://localhost:8080}") String publicBaseUrl) {
        this.jdbcTemplate = jdbcTemplate;
        this.simulationService = simulationService;
        this.examAccessService = examAccessService;
        this.examAttemptService = examAttemptService;
        this.emailService = emailService;
        this.userAccountService = userAccountService;
        this.certificateLinkService = certificateLinkService;
        this.certificationCatalog = certificationCatalog;
        this.publicBaseUrl = publicBaseUrl.trim().replaceAll("/+$", "");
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
                (resultSet, rowNumber) -> {
                    String email = resultSet.getString("username");
                    String role = resultSet.getString("authority").replace("ROLE_", "");
                    List<AttemptOption> attemptOptions = new ArrayList<>();
                    if ("USER".equals(role)) {
                        jdbcTemplate.query(
                                "SELECT exam_code FROM exam_access WHERE username = ? ORDER BY exam_code",
                                result -> {
                                    String examCode = result.getString("exam_code");
                                    CertificationCatalog.Certification certification =
                                            certificationCatalog.require(examCode);
                                    attemptOptions.add(new AttemptOption(certification.code(), certification.title(),
                                            examAttemptService.status(email, certification.code()).maxAttempts()));
                                }, email);
                    }
                    return new AdminUser(email, resultSet.getBoolean("enabled"), role,
                            resultSet.getString("account_type"),
                            resultSet.getObject("simulation_id", Long.class),
                            resultSet.getString("simulation_status"), List.copyOf(attemptOptions));
                });
        model.addAttribute("users", users);
        model.addAttribute("certifications", certificationCatalog.all());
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

    @PostMapping("/users/attempts")
    public String updateAttemptLimit(@RequestParam String learnerEmail, @RequestParam String examCode,
                                     @RequestParam int maxAttempts, RedirectAttributes redirectAttributes) {
        String normalizedEmail = learnerEmail.trim().toLowerCase(java.util.Locale.ROOT);
        Integer learnerCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users u JOIN authorities a ON u.username = a.username "
                        + "WHERE u.username = ? AND a.authority = 'ROLE_USER'",
                Integer.class, normalizedEmail);
        if (learnerCount == null || learnerCount != 1) {
            redirectAttributes.addFlashAttribute("attemptLimitError", "Select a valid learner account.");
            return "redirect:/admin/users";
        }
        Integer examAccessCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM exam_access WHERE username = ? AND exam_code = ?",
                Integer.class, normalizedEmail, examCode.trim().toUpperCase(java.util.Locale.ROOT));
        if (examAccessCount == null || examAccessCount != 1) {
            redirectAttributes.addFlashAttribute("attemptLimitError",
                    "Attempts can only be adjusted for certifications the learner has applied for.");
            return "redirect:/admin/users";
        }
        try {
            ExamAttemptService.AttemptStatus status =
                    examAttemptService.setMaxAttempts(normalizedEmail, examCode, maxAttempts);
            redirectAttributes.addFlashAttribute("attemptLimitMessage",
                    "Allowed attempts for " + normalizedEmail + " are now " + status.maxAttempts() + ".");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("attemptLimitError", exception.getMessage());
        }
        return "redirect:/admin/users";
    }

    @PostMapping("/simulations/generate")
    public String generateSimulation(@RequestParam String learnerEmail, @RequestParam String examCode,
                                     @RequestParam int simulationPercent) {
        simulationService.generate(learnerEmail, examCode, simulationPercent);
        return "redirect:/admin/users?simulationGenerated";
    }

    @GetMapping("/payments")
    public String payments(Model model) {
        model.addAttribute("payments", examAccessService.paymentsAwaitingReview());
        model.addAttribute("activeSection", "payments");
        return "admin-payments";
    }

    @PostMapping("/payments/approve")
    public String approvePayment(@RequestParam String learnerEmail, @RequestParam String examCode,
                                 RedirectAttributes redirectAttributes) {
        try {
            examAccessService.approvePayment(learnerEmail, examCode);
            redirectAttributes.addFlashAttribute("paymentMessage", "Payment checked. The exam is now active for " + learnerEmail + ".");
        } catch (IllegalArgumentException | IllegalStateException exception) {
            redirectAttributes.addFlashAttribute("paymentError", exception.getMessage());
        }
        return "redirect:/admin/payments";
    }

    @PostMapping("/payments/reject")
    public String rejectPayment(@RequestParam String learnerEmail, @RequestParam String examCode,
                                RedirectAttributes redirectAttributes) {
        try {
            examAccessService.rejectPayment(learnerEmail, examCode);
            redirectAttributes.addFlashAttribute("paymentMessage", "Payment was not accepted. The learner can submit it again.");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("paymentError", exception.getMessage());
        }
        return "redirect:/admin/payments";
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
        model.addAttribute("certification", certificationCatalog.require(simulation.examCode()));
        model.addAttribute("result", simulationService.result(simulation));
        model.addAttribute("questions", snapshot.questions());
        model.addAttribute("selectedAnswers", snapshot.answers());
        return "admin-exam-result";
    }

    @PostMapping("/simulations/{id}/certificate-email")
    public String emailSimulationCertificate(@PathVariable long id,
                                             @RequestParam(required = false, defaultValue = "") String recipient,
                                             RedirectAttributes redirectAttributes) {
        ExamSimulationService.ExamSimulation simulation = simulationService.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Exam result not found."));
        if (!"COMPLETED".equals(simulation.status())) {
            throw new IllegalStateException("The learner has not submitted this exam yet.");
        }
        ExamController.ExamResult result = simulationService.result(simulation);
        if (!result.passed()) {
            throw new IllegalStateException("A certificate can only be sent for a passed exam.");
        }

        String normalizedRecipient = recipient.isBlank()
                ? simulation.username()
                : recipient.trim();
        if (normalizedRecipient.length() > 254 || !normalizedRecipient.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            redirectAttributes.addFlashAttribute("certificateEmailError", "Enter a valid recipient email address.");
            return "redirect:/admin/simulations/" + id + "/result";
        }

        String learnerName = userAccountService.fullName(simulation.username());
        CertificationCatalog.Certification certification = certificationCatalog.require(simulation.examCode());
        String certificateId = "RKS-" + certification.code() + "-" + simulation.id();
        String token = certificateLinkService.issue(simulation.id());
        String certificateUrl = publicBaseUrl + "/certificates/" + token;
        try {
            emailService.sendCertificate(normalizedRecipient, learnerName,
                    certification.title(), certificateUrl, certificateId);
            redirectAttributes.addFlashAttribute("certificateEmailMessage",
                    "Certificate email sent to " + normalizedRecipient + ".");
        } catch (MailException | EmailService.MailPreparationException exception) {
            certificateLinkService.revoke(token);
            redirectAttributes.addFlashAttribute("certificateEmailError",
                    "Could not send the certificate email. Check the mail configuration and try again.");
        }
        return "redirect:/admin/simulations/" + id + "/result";
    }

    public record AdminUser(String email, boolean enabled, String role, String accountType,
                            Long simulationId, String simulationStatus, List<AttemptOption> attemptOptions) {
    }

    public record AttemptOption(String examCode, String examTitle, int maxAttempts) {
    }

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
