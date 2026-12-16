package com.example.rankisa.controller;

import com.example.rankisa.catalog.CertificationCatalog;
import com.example.rankisa.service.CertificateLinkService;
import com.example.rankisa.service.AdminIssuedCertificateService;
import com.example.rankisa.service.EmailService;
import com.example.rankisa.service.ExamAccessService;
import com.example.rankisa.service.ExamAttemptService;
import com.example.rankisa.service.ExamSimulationService;
import com.example.rankisa.service.InvoiceService;
import com.example.rankisa.service.UserAccountService;
import com.example.rankisa.service.SiteHitService;
import com.example.rankisa.service.StudyVideoService;
import org.springframework.mail.MailException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.provisioning.UserDetailsManager;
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
    private final AdminIssuedCertificateService adminIssuedCertificateService;
    private final CertificationCatalog certificationCatalog;
    private final SiteHitService siteHitService;
    private final InvoiceService invoiceService;
    private final StudyVideoService studyVideoService;
    private final UserDetailsManager userDetailsManager;
    private final String publicBaseUrl;

    public AdminController(JdbcTemplate jdbcTemplate, ExamSimulationService simulationService,
                           ExamAccessService examAccessService, ExamAttemptService examAttemptService,
                           EmailService emailService,
                           UserAccountService userAccountService,
                           UserDetailsManager userDetailsManager,
                           CertificateLinkService certificateLinkService,
                           AdminIssuedCertificateService adminIssuedCertificateService,
                           CertificationCatalog certificationCatalog,
                           SiteHitService siteHitService,
                           InvoiceService invoiceService,
                           StudyVideoService studyVideoService,
                           @Value("${rankisa.public-base-url:http://localhost:8080}") String publicBaseUrl) {
        this.jdbcTemplate = jdbcTemplate;
        this.simulationService = simulationService;
        this.examAccessService = examAccessService;
        this.examAttemptService = examAttemptService;
        this.emailService = emailService;
        this.userAccountService = userAccountService;
        this.certificateLinkService = certificateLinkService;
        this.adminIssuedCertificateService = adminIssuedCertificateService;
        this.certificationCatalog = certificationCatalog;
        this.siteHitService = siteHitService;
        this.invoiceService = invoiceService;
        this.studyVideoService = studyVideoService;
        this.userDetailsManager = userDetailsManager;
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
        model.addAttribute("certificationCount", certificationCatalog.all().size());
        SiteHitService.HitCounts siteHits = siteHitService.counts();
        model.addAttribute("siteHitCount", siteHits.external());
        model.addAttribute("siteHitsLast48Hours", siteHits.externalLast48Hours());
        model.addAttribute("localSiteHitCount", siteHits.local());
        model.addAttribute("activeSection", "dashboard");
        return "admin";
    }

    @GetMapping("/study-videos")
    public String studyVideos(Model model) {
        var saved = studyVideoService.all();
        model.addAttribute("studyVideos", certificationCatalog.all().stream()
                .map(certification -> new StudyVideoRow(
                        certification.code(),
                        certification.title(),
                        saved.getOrDefault(certification.code(), "")))
                .toList());
        model.addAttribute("activeSection", "study-videos");
        return "admin-study-videos";
    }

    @PostMapping("/study-videos")
    public String saveStudyVideo(@RequestParam String examCode, @RequestParam String youtubeUrl,
                                 RedirectAttributes redirectAttributes) {
        try {
            studyVideoService.save(examCode, youtubeUrl);
            redirectAttributes.addFlashAttribute("studyVideoMessage",
                    youtubeUrl == null || youtubeUrl.isBlank()
                            ? "Study video removed."
                            : "Study video saved for " + examCode.trim().toUpperCase(java.util.Locale.ROOT) + ".");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("studyVideoError", exception.getMessage());
        }
        return "redirect:/admin/study-videos";
    }

    @GetMapping("/certificates")
    public String issueCertificatePage(Model model) {
        model.addAttribute("certifications", certificationCatalog.all());
        model.addAttribute("activeSection", "certificates");
        model.addAttribute("certificateEnvironment", "prod");
        return "admin-certificates";
    }

    @PostMapping("/certificates")
    public String issueCertificate(@RequestParam String examCode, @RequestParam String recipient,
                                   @RequestParam String firstName, @RequestParam String lastName,
                                   @RequestParam String certificateEnvironment,
                                   RedirectAttributes redirectAttributes) {
        String normalizedRecipient = recipient.trim().toLowerCase(java.util.Locale.ROOT);
        String normalizedFirstName = firstName.trim();
        String normalizedLastName = lastName.trim();
        String normalizedEnvironment = certificateEnvironment.trim().toLowerCase(java.util.Locale.ROOT);
        if (!normalizedEnvironment.matches("local|prod")) {
            redirectAttributes.addFlashAttribute("certificateIssueError", "Select Local or Production.");
            return "redirect:/admin/certificates";
        }
        if (normalizedRecipient.length() > 254
                || !normalizedRecipient.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
                || normalizedFirstName.isBlank() || normalizedFirstName.length() > 80
                || normalizedLastName.isBlank() || normalizedLastName.length() > 80) {
            redirectAttributes.addFlashAttribute("certificateIssueError",
                    "Enter a valid email address and first and last names (up to 80 characters each).");
            return "redirect:/admin/certificates";
        }

        CertificationCatalog.Certification certification;
        try {
            certification = certificationCatalog.require(examCode.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("certificateIssueError", "Select a valid certification.");
            return "redirect:/admin/certificates";
        }

        var issued = adminIssuedCertificateService.issue(certification.code(), normalizedRecipient,
                normalizedFirstName, normalizedLastName);
        String certificateBaseUrl = "local".equals(normalizedEnvironment)
                ? "http://localhost:8080"
                : publicBaseUrl;
        String certificateUrl = certificateBaseUrl + "/certificates/" + issued.token();
        try {
            emailService.sendIssuedCertificate(normalizedRecipient, issued.fullName(),
                    certification.title(), certificateUrl, issued.certificateId());
            redirectAttributes.addFlashAttribute("certificateIssueMessage",
                    "Certificate " + issued.certificateId() + " sent to " + normalizedRecipient + ".");
        } catch (MailException | EmailService.MailPreparationException exception) {
            adminIssuedCertificateService.revoke(issued.token());
            redirectAttributes.addFlashAttribute("certificateIssueError",
                    "Could not send the certificate email. Check the mail configuration and try again.");
        }
        return "redirect:/admin/certificates";
    }

    @GetMapping("/invoices")
    public String issueInvoicePage(Model model) {
        model.addAttribute("certifications", certificationCatalog.all());
        model.addAttribute("activeSection", "invoices");
        return "admin-invoices";
    }

    @PostMapping("/invoices")
    public String issueInvoice(@RequestParam String examCode, @RequestParam String recipient,
                               @RequestParam String firstName, @RequestParam String lastName,
                               RedirectAttributes redirectAttributes) {
        String normalizedRecipient = recipient.trim().toLowerCase(java.util.Locale.ROOT);
        String normalizedFirstName = firstName.trim();
        String normalizedLastName = lastName.trim();
        if (normalizedRecipient.length() > 254
                || !normalizedRecipient.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
                || normalizedFirstName.isBlank() || normalizedFirstName.length() > 80
                || normalizedLastName.isBlank() || normalizedLastName.length() > 80) {
            redirectAttributes.addFlashAttribute("invoiceIssueError",
                    "Enter a valid email address and first and last names (up to 80 characters each).");
            return "redirect:/admin/invoices";
        }

        CertificationCatalog.Certification certification;
        try {
            certification = certificationCatalog.require(examCode.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("invoiceIssueError", "Select a valid certification.");
            return "redirect:/admin/invoices";
        }

        if (certification.feeRupees() <= 0) {
            redirectAttributes.addFlashAttribute("invoiceIssueError", "This certification has no fee to invoice.");
            return "redirect:/admin/invoices";
        }

        long issuedAt = System.currentTimeMillis();
        String pendingNumber = "TMP-" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Long invoiceId = jdbcTemplate.queryForObject(
                "INSERT INTO admin_issued_invoices (invoice_number, exam_code, recipient, first_name, last_name, "
                        + "amount_rupees, created_at) VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Long.class, pendingNumber, certification.code(), normalizedRecipient, normalizedFirstName,
                normalizedLastName, certification.feeRupees(), issuedAt);
        String invoiceNumber = "RKI-M" + String.format(java.util.Locale.ROOT, "%08d", invoiceId);
        jdbcTemplate.update("UPDATE admin_issued_invoices SET invoice_number = ? WHERE id = ?",
                invoiceNumber, invoiceId);

        try {
            String customerName = normalizedFirstName + " " + normalizedLastName;
            InvoiceService.Invoice invoice = invoiceService.createIssued(invoiceNumber, issuedAt, customerName,
                    normalizedRecipient, certification.title(), "External payment", certification.feeRupees());
            emailService.sendInvoice(normalizedRecipient, customerName, invoice);
            redirectAttributes.addFlashAttribute("invoiceIssueMessage",
                    "Invoice " + invoice.invoiceNumber() + " sent to " + normalizedRecipient + ".");
        } catch (MailException | EmailService.MailPreparationException
                 | InvoiceService.InvoiceGenerationException exception) {
            jdbcTemplate.update("DELETE FROM admin_issued_invoices WHERE id = ?", invoiceId);
            redirectAttributes.addFlashAttribute("invoiceIssueError",
                    "Could not send the invoice email. Check the mail configuration and try again.");
        }
        return "redirect:/admin/invoices";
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

    @PostMapping("/users/delete")
    public String deleteInternalLearner(@RequestParam String learnerEmail, RedirectAttributes redirectAttributes) {
        String normalizedEmail = learnerEmail.trim().toLowerCase(java.util.Locale.ROOT);
        Integer eligible = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users u JOIN authorities a ON u.username = a.username "
                        + "WHERE u.username = ? AND u.account_type = 'INTERNAL' AND a.authority = 'ROLE_USER' "
                        + "AND NOT EXISTS (SELECT 1 FROM authorities admin_role WHERE admin_role.username = u.username "
                        + "AND admin_role.authority = 'ROLE_ADMIN')",
                Integer.class, normalizedEmail);
        if (eligible == null || eligible != 1) {
            redirectAttributes.addFlashAttribute("accountDeleteError",
                    "Only internal accounts that are not administrators can be deleted.");
            return "redirect:/admin/users";
        }
        userDetailsManager.deleteUser(normalizedEmail);
        return "redirect:/admin/users?deleted";
    }

    @PostMapping("/simulations/generate")
    public String generateSimulation(@RequestParam String learnerEmail, @RequestParam String examCode,
                                     @RequestParam int simulationPercent) {
        simulationService.generate(learnerEmail, examCode, simulationPercent);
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

    public record StudyVideoRow(String code, String title, String youtubeUrl) {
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
