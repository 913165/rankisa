package com.example.rankisa.controller;

import com.example.rankisa.catalog.CertificationCatalog;
import com.example.rankisa.service.CredentialService;
import com.example.rankisa.service.ExamAccessService;
import com.example.rankisa.service.ExamAttemptService;
import com.example.rankisa.service.ExamSimulationService;
import com.example.rankisa.service.EmailService;
import com.example.rankisa.service.PasswordResetService;
import com.example.rankisa.service.PaymentService;
import com.example.rankisa.service.QuestionBankService;
import com.example.rankisa.service.StudyVideoService;
import com.example.rankisa.service.UserAccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Controller
public class AccountController {
    private static final Logger logger = LoggerFactory.getLogger(AccountController.class);
    private static final String EMAIL_PATTERN = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";
    private final UserAccountService userAccountService;
    private final JdbcTemplate jdbcTemplate;
    private final ExamSimulationService simulationService;
    private final ExamAccessService examAccessService;
    private final ExamAttemptService examAttemptService;
    private final CredentialService credentialService;
    private final CertificationCatalog catalog;
    private final StudyVideoService studyVideoService;
    private final QuestionBankService questionBankService;
    private final EmailService emailService;
    private final PaymentService paymentService;
    private final PasswordResetService passwordResetService;
    private final String publicBaseUrl;

    public AccountController(UserAccountService userAccountService, JdbcTemplate jdbcTemplate,
                             ExamSimulationService simulationService, ExamAccessService examAccessService,
                             ExamAttemptService examAttemptService, CredentialService credentialService,
                             CertificationCatalog catalog, StudyVideoService studyVideoService,
                             QuestionBankService questionBankService,
                             EmailService emailService, PaymentService paymentService,
                             PasswordResetService passwordResetService,
                             @Value("${rankisa.public-base-url:http://localhost:8080}") String publicBaseUrl) {
        this.userAccountService = userAccountService;
        this.jdbcTemplate = jdbcTemplate;
        this.simulationService = simulationService;
        this.examAccessService = examAccessService;
        this.examAttemptService = examAttemptService;
        this.credentialService = credentialService;
        this.catalog = catalog;
        this.studyVideoService = studyVideoService;
        this.questionBankService = questionBankService;
        this.emailService = emailService;
        this.paymentService = paymentService;
        this.passwordResetService = passwordResetService;
        this.publicBaseUrl = publicBaseUrl.trim().replaceAll("/+$", "");
    }

    @ModelAttribute("certifications")
    public List<CertificationCatalog.Certification> certifications() {
        return catalog.all();
    }

    @ModelAttribute
    public void resolveCsrfToken(HttpServletRequest request) {
        CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (csrfToken != null) {
            csrfToken.getToken();
        }
    }

    @GetMapping("/pricing")
    public String pricing(Authentication authentication, Model model) {
        model.addAttribute("signedIn", authentication != null);
        return "pricing";
    }

    @GetMapping("/pricing/{code}")
    public String certification(@PathVariable String code, Authentication authentication, Model model) {
        try {
            var certification = catalog.require(code);
            model.addAttribute("certification", certification);
            String studyVideoUrl = studyVideoService.find(certification.code()).orElse(null);
            model.addAttribute("studyVideoUrl", studyVideoUrl);
            model.addAttribute("studyVideoThumbnail", StudyVideoService.thumbnailUrl(studyVideoUrl));
        } catch (IllegalArgumentException ex) {
            return "redirect:/pricing";
        }
        model.addAttribute("signedIn", authentication != null);
        return "certification";
    }

    @GetMapping("/pricing/{code}/guide")
    public ResponseEntity<Resource> studyGuide(@PathVariable String code) {
        CertificationCatalog.Certification certification;
        try {
            certification = catalog.require(code);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.notFound().build();
        }
        Path path = Path.of("data", "guide", certification.code().toLowerCase(Locale.ROOT) + "-study-guide.pdf");
        if (!Files.isRegularFile(path)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + certification.code() + "-study-guide.pdf\"")
                .body(new FileSystemResource(path));
    }

    @GetMapping("/login")
    public String login(Authentication authentication) {
        if (isAnonymous(authentication)) {
            return "login";
        }
        return authenticatedHome(authentication);
    }

    @GetMapping("/")
    public String home(Authentication authentication, Model model) {
        if (isAnonymous(authentication)) {
            model.addAttribute("publicHome", true);
            model.addAttribute("publicHomeUrl", publicBaseUrl + "/");
            return "login";
        }
        return authenticatedHome(authentication);
    }

    private boolean isAnonymous(Authentication authentication) {
        return authentication == null || authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ANONYMOUS".equals(authority.getAuthority()));
    }

    private String authenticatedHome(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()))
                ? "redirect:/admin" : "redirect:/dashboard";
    }

    @GetMapping("/register")
    public String registerPage() {
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam String firstName,
                           @RequestParam String lastName,
                           @RequestParam String email,
                           @RequestParam String password,
                           @RequestParam String confirmPassword,
                           Model model) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        String normalizedFirstName = firstName.trim();
        String normalizedLastName = lastName.trim();
        if (normalizedFirstName.isBlank() || normalizedFirstName.length() > 80
                || normalizedLastName.isBlank() || normalizedLastName.length() > 80) {
            model.addAttribute("error", "Enter a first and last name, each no longer than 80 characters.");
            model.addAttribute("firstName", firstName);
            model.addAttribute("lastName", lastName);
            model.addAttribute("email", email);
            return "register";
        }
        if (!normalizedEmail.matches(EMAIL_PATTERN) || normalizedEmail.length() > 254) {
            model.addAttribute("error", "Enter a valid email address.");
            model.addAttribute("firstName", firstName);
            model.addAttribute("lastName", lastName);
            model.addAttribute("email", email);
            return "register";
        }
        int passwordBytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (passwordBytes < 10 || passwordBytes > 72) {
            model.addAttribute("error", "Use a password between 10 and 72 UTF-8 bytes.");
            model.addAttribute("firstName", firstName);
            model.addAttribute("lastName", lastName);
            model.addAttribute("email", email);
            return "register";
        }
        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "The passwords do not match.");
            model.addAttribute("firstName", firstName);
            model.addAttribute("lastName", lastName);
            model.addAttribute("email", email);
            return "register";
        }
        if (!userAccountService.register(normalizedFirstName, normalizedLastName, normalizedEmail, password)) {
            model.addAttribute("error", "An account with that email already exists.");
            model.addAttribute("firstName", firstName);
            model.addAttribute("lastName", lastName);
            model.addAttribute("email", email);
            return "register";
        }
        boolean welcomeSent = true;
        try {
            emailService.sendWelcome(normalizedEmail, normalizedFirstName);
        } catch (MailException exception) {
            welcomeSent = false;
            logger.error("Account was created, but the welcome email could not be sent to {}.",
                    normalizedEmail, exception);
        }
        try {
            emailService.notifyNewAccount(normalizedFirstName, normalizedLastName, normalizedEmail);
        } catch (MailException exception) {
            logger.error("Account was created, but the new-account notice could not be sent.", exception);
        }
        return welcomeSent
                ? "redirect:/login?registered"
                : "redirect:/login?registered&welcomeEmailFailed";
    }

    @GetMapping("/forgot-password")
    public String forgotPasswordPage() {
        return "forgot-password";
    }

    @PostMapping("/forgot-password")
    public String forgotPassword(@RequestParam String email, Model model) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (!normalizedEmail.matches(EMAIL_PATTERN) || normalizedEmail.length() > 254) {
            model.addAttribute("error", "Enter a valid email address.");
            model.addAttribute("email", email);
            return "forgot-password";
        }
        String token = passwordResetService.createToken(normalizedEmail);
        if (token != null) {
            String resetUrl = publicBaseUrl + "/reset-password?token=" + token;
            try {
                String firstName = userAccountService.profile(normalizedEmail).firstName();
                emailService.sendPasswordReset(normalizedEmail, firstName.isBlank() ? "there" : firstName, resetUrl);
            } catch (MailException exception) {
                logger.error("The password reset email could not be sent to {}.", normalizedEmail, exception);
                model.addAttribute("error", "We couldn't send the reset email. Please try again.");
                model.addAttribute("email", email);
                return "forgot-password";
            }
        }
        return "redirect:/forgot-password?sent";
    }

    @GetMapping("/reset-password")
    public String resetPasswordPage(@RequestParam(required = false) String token, Model model) {
        if (token == null || token.isBlank()) {
            model.addAttribute("error", "This reset link is invalid or has expired. Request a new one.");
            return "reset-password";
        }
        model.addAttribute("token", token);
        return "reset-password";
    }

    @PostMapping("/reset-password")
    public String resetPassword(@RequestParam String token,
                                @RequestParam String password,
                                @RequestParam String confirmPassword,
                                Model model) {
        int passwordBytes = password.getBytes(StandardCharsets.UTF_8).length;
        if (passwordBytes < 10 || passwordBytes > 72) {
            model.addAttribute("error", "Use a password between 10 and 72 UTF-8 bytes.");
            model.addAttribute("token", token);
            return "reset-password";
        }
        if (!password.equals(confirmPassword)) {
            model.addAttribute("error", "The passwords do not match.");
            model.addAttribute("token", token);
            return "reset-password";
        }
        if (!passwordResetService.resetPassword(token, password)) {
            model.addAttribute("error", "This reset link is invalid or has expired. Request a new one.");
            return "reset-password";
        }
        return "redirect:/login?passwordReset";
    }

    @GetMapping("/profile")
    public String profile(Authentication authentication, Model model) {
        UserAccountService.Profile profile = userAccountService.profile(authentication.getName());
        model.addAttribute("firstName", profile.firstName());
        model.addAttribute("lastName", profile.lastName());
        model.addAttribute("email", authentication.getName());
        return "profile";
    }

    @PostMapping("/profile")
    public String updateProfile(Authentication authentication,
                                @RequestParam String firstName,
                                @RequestParam String lastName,
                                Model model) {
        String normalizedFirstName = firstName.trim();
        String normalizedLastName = lastName.trim();
        if (normalizedFirstName.isBlank() || normalizedFirstName.length() > 80
                || normalizedLastName.isBlank() || normalizedLastName.length() > 80) {
            model.addAttribute("error", "Enter a first and last name, each no longer than 80 characters.");
            model.addAttribute("firstName", firstName);
            model.addAttribute("lastName", lastName);
            model.addAttribute("email", authentication.getName());
            return "profile";
        }
        userAccountService.updateName(authentication.getName(), normalizedFirstName, normalizedLastName);
        return "redirect:/profile?updated";
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, HttpSession session, Model model) {
        model.addAttribute("email", authentication.getName());
        String accountType = jdbcTemplate.queryForObject(
                "SELECT account_type FROM users WHERE username = ?", String.class,
                authentication.getName().toLowerCase(Locale.ROOT));
        model.addAttribute("internalAccount", "INTERNAL".equals(accountType));
        var simulation = simulationService.latestForLearner(authentication.getName()).orElse(null);
        model.addAttribute("simulation", simulation);
        if (simulation != null) {
            model.addAttribute("simulationCertification", catalog.require(simulation.examCode()));
        }
        List<LearnerExam> exams = new ArrayList<>();
        for (CertificationCatalog.Certification certification : catalog.all()) {
            ExamAccessService.AccessQuote access = examAccessService.quote(authentication.getName(), certification.code());
            int questionCount = questionBankService.questions(certification.code()).size();
            ExamAttemptService.AttemptStatus attempts =
                    examAttemptService.status(authentication.getName(), certification.code());
            var paidPayment = paymentService.latestPaidForLearner(authentication.getName(), certification.code())
                    .orElse(null);
            String invoiceTransactionId = paidPayment == null ? null : paidPayment.transactionId();
            boolean invoiceEmailSent = paidPayment != null && paidPayment.invoiceEmailSentAt() != null;
            CredentialService.Share credential = attempts.passed()
                    ? credentialService.share(authentication.getName(), certification.code()) : null;
            var attemptHistory = examAttemptService.results(authentication.getName(), certification.code());
            exams.add(new LearnerExam(
                    certification.code(),
                    certification.title(),
                    certification.levelLabel(),
                    certification.summary(),
                    questionCount,
                    certification.durationMinutes(),
                    certification.passPercent(),
                    certification.passingScore(questionCount),
                    access.amountDue(),
                    access.unlocked(),
                    ExamController.inProgress(session, certification.code()),
                    ExamController.submitted(session, certification.code()),
                    attempts.attemptsUsed(),
                    attempts.attemptsRemaining(),
                    attempts.passed(),
                    access.discountCode(),
                    access.discountPercent(),
                    invoiceTransactionId,
                    invoiceEmailSent,
                    credential == null ? null : credential.certificateId(),
                    credential == null ? null : credential.publicUrl(),
                    credential == null ? null : credential.linkedInUrl(),
                    credential == null ? null : credential.expiresOnLabel(),
                    attemptHistory));
        }
        model.addAttribute("exams", exams);
        return "dashboard";
    }

    public record LearnerExam(String code, String title, String levelLabel, String summary, int questionCount,
                              int durationMinutes, int passPercent, int passingScore, int amountDue, boolean unlocked,
                              boolean inProgress, boolean submitted, int attemptsUsed,
                              int attemptsRemaining, boolean passed, String discountCode, Integer discountPercent,
                              String invoiceTransactionId, boolean invoiceEmailSent,
                              String certificateId, String credentialUrl, String linkedInUrl,
                              String credentialExpiresOn,
                              java.util.List<ExamAttemptService.AttemptResult> attemptHistory) {
    }
}
