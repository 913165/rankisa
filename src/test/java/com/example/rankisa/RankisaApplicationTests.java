package com.example.rankisa;

import com.example.rankisa.controller.ExamController;
import com.example.rankisa.controller.ExamSimulationController;
import com.example.rankisa.controller.AdminController;
import com.example.rankisa.controller.CertificateDownloadController;
import com.example.rankisa.controller.CredentialController;
import com.example.rankisa.service.CredentialService;
import com.example.rankisa.catalog.CertificationCatalog;
import com.example.rankisa.service.CertificateTemplateService;
import com.example.rankisa.service.AdminIssuedCertificateService;
import com.example.rankisa.service.EmailService;
import com.example.rankisa.service.ExamAccessService;
import com.example.rankisa.service.ExamAttemptService;
import com.example.rankisa.service.ExamSimulationService;
import com.example.rankisa.service.PaymentService;
import com.example.rankisa.service.QuestionBankService;
import com.example.rankisa.service.UserAccountService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.UserDetailsManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = {
        "rankisa.payment.mode=mock",
        "rankisa.admin.email=admin@rankisa.in",
        "rankisa.admin.password=sam123#",
        "rankisa.test-user.email=datatest@rankisa.in",
        "rankisa.test-user.password=datatest123#",
        "rankisa.test-user.previous-email=datatest@example.com"
})
@org.springframework.test.context.TestPropertySource(properties = "rankisa.public-base-url=https://rankisa.example")
class RankisaApplicationTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserDetailsManager userDetailsManager;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    @Qualifier("provisionInitialAdmin")
    private CommandLineRunner provisionInitialAdmin;

    @Autowired
    @Qualifier("provisionTestLearner")
    private CommandLineRunner provisionTestLearner;

    @Autowired
    private QuestionBankService questionBankService;

    @Autowired
    private CertificationCatalog certificationCatalog;

    @Autowired
    private ExamSimulationService simulationService;

    @Autowired
    private ExamAccessService examAccessService;

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private ExamAttemptService examAttemptService;

    @Autowired
    private ExamController examController;

    @Autowired
    private ExamSimulationController simulationController;

    @Autowired
    private AdminController adminController;

    @Autowired
    private CertificateDownloadController certificateDownloadController;

    @Autowired
    private CredentialController credentialController;

    @Autowired
    private CredentialService credentialService;

    @Autowired
    private AdminIssuedCertificateService adminIssuedCertificateService;

    @Autowired
    private CertificateTemplateService certificateTemplateService;

    @Autowired
    private UserAccountService userAccountService;

    @Autowired
    private com.example.rankisa.controller.AccountController accountController;

    @Autowired
    private com.example.rankisa.service.StudyVideoService studyVideoService;

    @MockitoBean
    private EmailService emailService;
    private String issuedCertificateTestEmail;

    @AfterEach
    void clearTestLearnerName() {
        jdbcTemplate.update("UPDATE users SET first_name = '', last_name = '' WHERE username = ?",
                "datatest@rankisa.in");
        if (issuedCertificateTestEmail != null) {
            jdbcTemplate.update("DELETE FROM admin_issued_certificates WHERE recipient = ?", issuedCertificateTestEmail);
            issuedCertificateTestEmail = null;
        }
    }

    @Test
    void adminCanAttachAYoutubeStudyVideoToACertification() {
        String url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ";
        try {
            var saved = new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap();
            Assertions.assertEquals("redirect:/admin/study-videos",
                    adminController.saveStudyVideo("caa", url, saved));
            Assertions.assertTrue(saved.getFlashAttributes().get("studyVideoMessage").toString().contains("CAA"));

            var model = new org.springframework.ui.ExtendedModelMap();
            Assertions.assertEquals("certification", accountController.certification("CAA", null, model));
            Assertions.assertEquals(url, model.getAttribute("studyVideoUrl"));
            Assertions.assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
                    model.getAttribute("studyVideoThumbnail"));
            Assertions.assertEquals("https://i.ytimg.com/vi/nPGnFs6sg3A/hqdefault.jpg",
                    com.example.rankisa.service.StudyVideoService.thumbnailUrl(
                            "https://youtu.be/nPGnFs6sg3A?si=abc"));
            Assertions.assertNull(com.example.rankisa.service.StudyVideoService.thumbnailUrl(
                    "https://www.youtube.com/playlist?list=PLtestplaylist"));

            Assertions.assertThrows(IllegalArgumentException.class,
                    () -> studyVideoService.save("CAA", "https://example.com/watch?v=abc"));
            var cleared = new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap();
            adminController.saveStudyVideo("CAA", "  ", cleared);
            Assertions.assertTrue(studyVideoService.find("CAA").isEmpty());
        } finally {
            jdbcTemplate.update("DELETE FROM certification_study_videos WHERE exam_code = 'CAA'");
        }
    }

    @Test
    void adminCanIssueCertificateAndRecipientCanDownloadIt() {
        issuedCertificateTestEmail = "manual-cert-" + java.util.UUID.randomUUID() + "@example.com";
        var attributes = new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap();
        Assertions.assertEquals("redirect:/admin/certificates",
                adminController.issueCertificate("CAA", " " + issuedCertificateTestEmail + " ",
                        "Taylor", "Example", "local", attributes));
        Assertions.assertTrue(attributes.getFlashAttributes().containsKey("certificateIssueMessage"));

        var certificateUrl = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(emailService).sendIssuedCertificate(
                org.mockito.ArgumentMatchers.eq(issuedCertificateTestEmail),
                org.mockito.ArgumentMatchers.eq("Taylor Example"),
                org.mockito.ArgumentMatchers.eq(certificationCatalog.require("CAA").title()),
                certificateUrl.capture(),
                org.mockito.ArgumentMatchers.startsWith("RKS-CAA-"));
        Assertions.assertTrue(certificateUrl.getValue().startsWith("http://localhost:8080/certificates/"));

        String token = certificateUrl.getValue().substring(certificateUrl.getValue().lastIndexOf('/') + 1);
        var response = certificateDownloadController.downloadCertificate(token);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertTrue(response.getBody().contains("Taylor Example"));
        Assertions.assertTrue(response.getBody().contains("RKS-CAA-"));
        adminIssuedCertificateService.revoke(token);
    }

    @Test
    void passedExamPublishesACredentialThatLinkedInCanOpen() {
        String email = "credential-" + java.util.UUID.randomUUID() + "@example.com";
        if (userDetailsManager.userExists(email)) {
            userDetailsManager.deleteUser(email);
        }
        userDetailsManager.createUser(User.withUsername(email)
                .password(passwordEncoder.encode("credential-test-password"))
                .authorities("ROLE_USER")
                .build());
        jdbcTemplate.update("UPDATE users SET first_name = ?, last_name = ? WHERE username = ?",
                "Ada", "Lovelace", email);
        try {
            examAttemptService.completeAttempt(email, "CABA", true);
            CredentialService.Share share = credentialService.share(email, "CABA");
            Assertions.assertEquals(share.certificateId(), credentialService.share(email, "CABA").certificateId());
            Assertions.assertTrue(share.publicUrl().startsWith("https://rankisa.example/credentials/RKS-CABA-"));
            Assertions.assertTrue(share.linkedInUrl().contains("startTask=CERTIFICATION_NAME"));
            Assertions.assertTrue(share.linkedInUrl().contains("organizationName=RANKISA"));
            Assertions.assertTrue(share.linkedInUrl().contains("certUrl="));
            Assertions.assertEquals(share.issuedOn().plusYears(3), share.expiresOn());
            Assertions.assertTrue(share.linkedInUrl().contains("expirationYear=" + share.expiresOn().getYear()));
            Assertions.assertTrue(share.linkedInUrl().contains(share.certificateId()));

            var page = credentialController.credential(share.certificateId());
            Assertions.assertEquals(HttpStatus.OK, page.getStatus());
            Assertions.assertEquals(Boolean.TRUE, page.getModel().get("verified"));
            var credential = (CredentialService.PublicCredential) page.getModel().get("credential");
            Assertions.assertEquals("Ada Lovelace", credential.holderName());
            Assertions.assertEquals(certificationCatalog.require("CABA").title(), credential.certificationTitle());
            Assertions.assertEquals(share.expiresOnLabel(), credential.expiresOnLabel());
            Assertions.assertFalse(credential.expired());

            var missing = credentialController.credential("RKS-CABA-DOESNOTEXIST");
            Assertions.assertEquals(HttpStatus.NOT_FOUND, missing.getStatus());
            Assertions.assertEquals(Boolean.FALSE, missing.getModel().get("verified"));

            var issued = adminIssuedCertificateService.issue("CAD", "issued-cred@example.com", "Grace", "Hopper");
            try {
                var issuedPage = credentialController.credential(issued.certificateId());
                Assertions.assertEquals(HttpStatus.OK, issuedPage.getStatus());
                Assertions.assertEquals("Grace Hopper",
                        ((CredentialService.PublicCredential) issuedPage.getModel().get("credential")).holderName());
            } finally {
                adminIssuedCertificateService.revoke(issued.token());
            }
        } finally {
            jdbcTemplate.update("DELETE FROM exam_attempts WHERE username = ?", email);
            userDetailsManager.deleteUser(email);
        }
    }

    @Test
    void invalidManualCertificateRequestDoesNotCreateOrEmailCertificate() {
        var attributes = new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap();
        Assertions.assertEquals("redirect:/admin/certificates",
                adminController.issueCertificate("UNKNOWN", "not-an-email", "", "Example", "local", attributes));
        Assertions.assertTrue(attributes.getFlashAttributes().containsKey("certificateIssueError"));
        org.mockito.Mockito.verifyNoInteractions(emailService);
        Assertions.assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM admin_issued_certificates WHERE recipient = ?",
                Integer.class, "not-an-email"));
    }

    @Test
    void adminCanEmailInvoiceToSomeoneWhoPaidOutsideRankisa() {
        String recipient = "outside-pay-" + java.util.UUID.randomUUID() + "@example.com";
        try {
            var attributes = new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap();
            Assertions.assertEquals("redirect:/admin/invoices",
                    adminController.issueInvoice("caa", " " + recipient + " ", "Ada", "Lovelace", attributes));
            Assertions.assertTrue(String.valueOf(attributes.getFlashAttributes().get("invoiceIssueMessage"))
                    .contains("sent to " + recipient));
            verify(emailService).sendInvoice(
                    org.mockito.ArgumentMatchers.eq(recipient),
                    org.mockito.ArgumentMatchers.eq("Ada Lovelace"),
                    org.mockito.ArgumentMatchers.argThat(invoice ->
                            invoice.invoiceNumber().startsWith("RKI-M")
                                    && invoice.totalAmount().toPlainString().equals("1999.00")));
            Assertions.assertEquals(0, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM users WHERE username = ?", Integer.class, recipient));
        } finally {
            jdbcTemplate.update("DELETE FROM admin_issued_invoices WHERE recipient = ?", recipient);
        }
    }

    @Test
    void invalidInvoiceRequestDoesNotEmailInvoice() {
        var attributes = new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap();
        Assertions.assertEquals("redirect:/admin/invoices",
                adminController.issueInvoice("CAA", "not-an-email", "", "Example", attributes));
        Assertions.assertTrue(attributes.getFlashAttributes().containsKey("invoiceIssueError"));
        org.mockito.Mockito.verify(emailService, org.mockito.Mockito.never()).sendInvoice(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any());
        Assertions.assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM admin_issued_invoices WHERE recipient = ?",
                Integer.class, "not-an-email"));
    }

    @Test
    void loadsAllQuestionsAndExpectedDifficultyDistributionFromJson() {
        var questions = questionBankService.questions();

        Assertions.assertTrue(accountController.certifications().stream()
                .anyMatch(certification -> "CAAP".equals(certification.code())));
        Assertions.assertEquals(60, questions.size());
        Assertions.assertEquals(60, questionBankService.questions("CAA").size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 40L,
                QuestionBankService.Level.INTERMEDIATE, 20L), questionBankService.questions("CAA").stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 20L,
                QuestionBankService.Level.INTERMEDIATE, 25L,
                QuestionBankService.Level.ADVANCED, 15L), questions.stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));
        Assertions.assertEquals(60, questionBankService.questions("CAIA").size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 10L,
                QuestionBankService.Level.INTERMEDIATE, 20L,
                QuestionBankService.Level.ADVANCED, 30L), questionBankService.questions("CAIA").stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));
        Assertions.assertEquals(60, questionBankService.questions("CGAS").size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 20L,
                QuestionBankService.Level.INTERMEDIATE, 25L,
                QuestionBankService.Level.ADVANCED, 15L), questionBankService.questions("CGAS").stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));
        Assertions.assertEquals(60, questionBankService.questions("CAAP").size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 20L,
                QuestionBankService.Level.INTERMEDIATE, 25L,
                QuestionBankService.Level.ADVANCED, 15L), questionBankService.questions("CAAP").stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));
        Assertions.assertTrue(questions.stream().allMatch(question ->
                question.options().size() == 4
                        && question.correctIndex() >= 0
                        && question.correctIndex() < question.options().size()));
    }

    @Test
    void generativeAiSpecialistUsesTheProvidedStudyGuideAndQuestionBank() {
        var certification = certificationCatalog.require("CGAS");

        Assertions.assertEquals("Certified Generative AI Specialist (CGAS)", certification.title());
        Assertions.assertEquals(1999, certification.feeRupees());
        Assertions.assertEquals(60, questionBankService.questions(certification.code()).size());
        Assertions.assertTrue(Files.isRegularFile(Path.of("data", "guide", "cgas-study-guide.pdf")));

        var guide = accountController.studyGuide("CGAS");
        Assertions.assertEquals(org.springframework.http.HttpStatus.OK, guide.getStatusCode());
        Assertions.assertEquals(org.springframework.http.MediaType.APPLICATION_PDF, guide.getHeaders().getContentType());
        Assertions.assertTrue(guide.getHeaders().getFirst("Content-Disposition").contains("CGAS-study-guide.pdf"));
    }

    @Test
    void agenticAiSpecialistUsesTheProvidedStudyGuideAndQuestionBank() {
        var certification = certificationCatalog.require("CAAIS");

        Assertions.assertEquals("Certified Agentic AI Specialist (CAAIS)", certification.title());
        Assertions.assertEquals("SPECIALIST LEVEL", certification.levelLabel());
        Assertions.assertEquals(1999, certification.feeRupees());
        Assertions.assertEquals(60, questionBankService.questions(certification.code()).size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 14L,
                QuestionBankService.Level.INTERMEDIATE, 26L,
                QuestionBankService.Level.ADVANCED, 20L), questionBankService.questions("CAAIS").stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));
        Assertions.assertTrue(Files.isRegularFile(Path.of("data", "guide", "caais-study-guide.pdf")));

        var guide = accountController.studyGuide("CAAIS");
        Assertions.assertEquals(org.springframework.http.HttpStatus.OK, guide.getStatusCode());
        Assertions.assertEquals(org.springframework.http.MediaType.APPLICATION_PDF, guide.getHeaders().getContentType());
        Assertions.assertEquals("attachment; filename=\"CAAIS-study-guide.pdf\"",
                guide.getHeaders().getFirst("Content-Disposition"));
    }

    @Test
    void aiPoweredHrProfessionalUsesTheProvidedStudyGuideAndQuestionBank() {
        var certification = certificationCatalog.require("CAHRP");

        Assertions.assertEquals("Certified AI-Powered HR Professional (CAHRP)", certification.title());
        Assertions.assertEquals("PROFESSIONAL LEVEL", certification.levelLabel());
        Assertions.assertEquals(1999, certification.feeRupees());
        Assertions.assertEquals(60, questionBankService.questions(certification.code()).size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 20L,
                QuestionBankService.Level.INTERMEDIATE, 25L,
                QuestionBankService.Level.ADVANCED, 15L), questionBankService.questions(certification.code()).stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));
        Assertions.assertTrue(Files.isRegularFile(Path.of("data", "guide", "cahrp-study-guide.pdf")));

        var guide = accountController.studyGuide("CAHRP");
        Assertions.assertEquals(org.springframework.http.HttpStatus.OK, guide.getStatusCode());
        Assertions.assertEquals(org.springframework.http.MediaType.APPLICATION_PDF, guide.getHeaders().getContentType());
        Assertions.assertEquals("attachment; filename=\"CAHRP-study-guide.pdf\"",
                guide.getHeaders().getFirst("Content-Disposition"));
    }

    @Test
    void aiFinanceProfessionalUsesTheProvidedStudyGuideAndQuestionBank() {
        var certification = certificationCatalog.require("CAIFP");

        Assertions.assertEquals("Certified AI Finance Professional (CAIFP)", certification.title());
        Assertions.assertEquals("PROFESSIONAL LEVEL", certification.levelLabel());
        Assertions.assertEquals(1999, certification.feeRupees());
        Assertions.assertEquals(60, questionBankService.questions(certification.code()).size());
        Assertions.assertTrue(Files.isRegularFile(Path.of("data", "guide", "caifp-study-guide.pdf")));

        var guide = accountController.studyGuide("CAIFP");
        Assertions.assertEquals(org.springframework.http.HttpStatus.OK, guide.getStatusCode());
        Assertions.assertEquals(org.springframework.http.MediaType.APPLICATION_PDF, guide.getHeaders().getContentType());
        Assertions.assertEquals("attachment; filename=\"CAIFP-study-guide.pdf\"",
                guide.getHeaders().getFirst("Content-Disposition"));
    }

    @Test
    void aiMarketingProfessionalUsesTheProvidedStudyGuideAndQuestionBank() {
        var certification = certificationCatalog.require("CAIMP");

        Assertions.assertEquals("Certified AI Marketing Professional (CAIMP)", certification.title());
        Assertions.assertEquals("PROFESSIONAL LEVEL", certification.levelLabel());
        Assertions.assertEquals(1999, certification.feeRupees());
        Assertions.assertEquals(60, questionBankService.questions(certification.code()).size());
        Assertions.assertTrue(Files.isRegularFile(Path.of("data", "guide", "caimp-study-guide.pdf")));

        var guide = accountController.studyGuide("CAIMP");
        Assertions.assertEquals(org.springframework.http.HttpStatus.OK, guide.getStatusCode());
        Assertions.assertEquals(org.springframework.http.MediaType.APPLICATION_PDF, guide.getHeaders().getContentType());
        Assertions.assertEquals("attachment; filename=\"CAIMP-study-guide.pdf\"",
                guide.getHeaders().getFirst("Content-Disposition"));
    }

    @Test
    void aiArchitectProfessionalCertificationIsPricedAt1999Rupees() {
        Assertions.assertEquals(1999, certificationCatalog.require("CAIA").feeRupees());
    }

    @Test
    void configuredAdminPasswordIsSynchronizedWhenItChanges() throws Exception {
        UserDetails admin = userDetailsManager.loadUserByUsername("admin@rankisa.in");
        userDetailsManager.updateUser(User.withUserDetails(admin)
                .password(passwordEncoder.encode("stale-test-password"))
                .build());

        provisionInitialAdmin.run(new String[0]);

        UserDetails synchronizedAdmin = userDetailsManager.loadUserByUsername("admin@rankisa.in");
        Assertions.assertTrue(passwordEncoder.matches("sam123#", synchronizedAdmin.getPassword()));
        Assertions.assertTrue(synchronizedAdmin.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())));
    }

    @Test
    void provisionsConfiguredTestLearnerWithoutChangingItsRole() throws Exception {
        UserDetails learner = userDetailsManager.loadUserByUsername("datatest@rankisa.in");
        userDetailsManager.updateUser(User.withUserDetails(learner)
                .password(passwordEncoder.encode("stale-test-password"))
                .build());

        provisionTestLearner.run(new String[0]);

        UserDetails synchronizedLearner = userDetailsManager.loadUserByUsername("datatest@rankisa.in");
        Assertions.assertTrue(passwordEncoder.matches("datatest123#", synchronizedLearner.getPassword()));
        Assertions.assertTrue(synchronizedLearner.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_USER".equals(authority.getAuthority())));
        Assertions.assertFalse(synchronizedLearner.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())));
        Assertions.assertEquals("INTERNAL", jdbcTemplate.queryForObject(
                "SELECT account_type FROM users WHERE username = ?", String.class, "datatest@rankisa.in"));
    }

    @Test
    void migratesTheConfiguredTestLearnerFromItsPreviousEmail() throws Exception {
        userDetailsManager.deleteUser("datatest@rankisa.in");
        userDetailsManager.createUser(User.withUsername("datatest@example.com")
                .password(passwordEncoder.encode("old-test-password"))
                .authorities("ROLE_USER")
                .build());

        provisionTestLearner.run(new String[0]);

        Assertions.assertFalse(userDetailsManager.userExists("datatest@example.com"));
        Assertions.assertTrue(userDetailsManager.userExists("datatest@rankisa.in"));
        Assertions.assertEquals("INTERNAL", jdbcTemplate.queryForObject(
                "SELECT account_type FROM users WHERE username = ?", String.class, "datatest@rankisa.in"));
    }

    @Test
    void generatesSimulationOnlyForInternalLearnersWithConfiguredScore() {
        jdbcTemplate.update("UPDATE users SET first_name = ?, last_name = ? WHERE username = ?",
                "Data", "Test", "datatest@rankisa.in");
        long simulationId = simulationService.generate("datatest@rankisa.in", 80);

        var simulation = simulationService.findForLearner(simulationId, "datatest@rankisa.in").orElseThrow();
        Assertions.assertEquals(80, simulation.simulationPercent());
        Assertions.assertEquals("READY", simulation.status());
        var snapshot = simulationService.snapshot(simulation);
        long correctAnswers = java.util.stream.IntStream.range(0, snapshot.questions().size())
                .filter(index -> snapshot.answers().get(index) == snapshot.questions().get(index).correctIndex())
                .count();
        Assertions.assertEquals(48, correctAnswers);
        Assertions.assertTrue(snapshot.answers().stream().allMatch(answer -> answer != null));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> simulationService.generate("datatest@rankisa.in", 75));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> simulationService.generate("datatest@example.com", 70));

        var activeSimulation = simulationService.startOrResume(simulationId, "datatest@rankisa.in");
        var submittedAnswers = new java.util.ArrayList<>(snapshot.answers());
        submittedAnswers.set(0, snapshot.questions().get(0).correctIndex());
        var result = new ExamController.ExamResult(42, 60, 42, true, 60, false);
        simulationService.complete(activeSimulation, result,
                new ExamSimulationService.Snapshot(snapshot.questions(), activeSimulation.startedAt(), submittedAnswers));

        var completedSimulation = simulationService.findById(simulationId).orElseThrow();
        Assertions.assertEquals("COMPLETED", completedSimulation.status());
        Assertions.assertEquals(snapshot.questions().get(0).correctIndex(),
                simulationService.snapshot(completedSimulation).answers().get(0));

        var learnerAuthentication = new UsernamePasswordAuthenticationToken(
                "datatest@rankisa.in", "n/a", AuthorityUtils.createAuthorityList("ROLE_USER"));
        var certificateResponse = simulationController.downloadCertificate(simulationId, learnerAuthentication);
        Assertions.assertEquals(HttpStatus.OK, certificateResponse.getStatusCode());
        Assertions.assertTrue(certificateResponse.getBody().contains("name=Data+Test"));
        Assertions.assertTrue(certificateResponse.getBody().contains("RKS-CAP-" + simulationId));

        adminController.emailSimulationCertificate(
                simulationId, "alternate@example.com",
                new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap());
        verify(emailService).sendCertificate(
                org.mockito.ArgumentMatchers.eq("alternate@example.com"),
                org.mockito.ArgumentMatchers.eq("Data Test"),
                org.mockito.ArgumentMatchers.eq("Certified AI Professional (CAP) – Advanced Level"),
                org.mockito.ArgumentMatchers.argThat(url -> url.matches(
                        "https://rankisa\\.example/certificates/[A-Za-z0-9_-]{43}")),
                org.mockito.ArgumentMatchers.eq("RKS-CAP-" + simulationId));
        adminController.emailSimulationCertificate(
                simulationId, "", new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap());
        verify(emailService).sendCertificate(
                org.mockito.ArgumentMatchers.eq("datatest@rankisa.in"),
                org.mockito.ArgumentMatchers.eq("Data Test"),
                org.mockito.ArgumentMatchers.eq("Certified AI Professional (CAP) – Advanced Level"),
                org.mockito.ArgumentMatchers.argThat(url -> url.matches(
                        "https://rankisa\\.example/certificates/[A-Za-z0-9_-]{43}")),
                org.mockito.ArgumentMatchers.eq("RKS-CAP-" + simulationId));
        var linkCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(emailService, org.mockito.Mockito.times(2)).sendCertificate(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                linkCaptor.capture(),
                org.mockito.ArgumentMatchers.anyString());
        String certificateUrl = linkCaptor.getValue();
        String token = certificateUrl.substring(certificateUrl.lastIndexOf('/') + 1);
        var emailedCertificate = certificateDownloadController.downloadCertificate(token);
        Assertions.assertEquals(HttpStatus.OK, emailedCertificate.getStatusCode());
        Assertions.assertTrue(emailedCertificate.getBody().contains("name=Data+Test"));
        Assertions.assertEquals(HttpStatus.NOT_FOUND,
                certificateDownloadController.downloadCertificate("invalid-token").getStatusCode());
        var otherLearnerAuthentication = new UsernamePasswordAuthenticationToken(
                "other@example.com", "n/a", AuthorityUtils.createAuthorityList("ROLE_USER"));
        Assertions.assertEquals(HttpStatus.NOT_FOUND,
                simulationController.downloadCertificate(simulationId, otherLearnerAuthentication).getStatusCode());

        long generativeAiSimulationId = simulationService.generate("datatest@rankisa.in", "CGAS", 60);
        var generativeAiSimulation = simulationService.findForLearner(
                generativeAiSimulationId, "datatest@rankisa.in").orElseThrow();
        Assertions.assertEquals("CGAS", generativeAiSimulation.examCode());
        Assertions.assertEquals(60, simulationService.snapshot(generativeAiSimulation).questions().size());
        String generatedPrompt = simulationService.snapshot(generativeAiSimulation).questions().get(0).prompt();
        Assertions.assertTrue(questionBankService.questions("CGAS").stream()
                .anyMatch(question -> question.prompt().equals(generatedPrompt)));
        var generativeAiAuthentication = new UsernamePasswordAuthenticationToken(
                "datatest@rankisa.in", "n/a", AuthorityUtils.createAuthorityList("ROLE_USER"));
        var activeGenerativeAiSimulation = simulationService.startOrResume(
                generativeAiSimulationId, "datatest@rankisa.in");
        var examModel = new org.springframework.ui.ExtendedModelMap();
        Assertions.assertEquals("exam", simulationController.exam(
                generativeAiSimulationId, generativeAiAuthentication, examModel));
        Assertions.assertEquals(certificationCatalog.require("CGAS").title(), examModel.get("examTitle"));
        var generativeAiSnapshot = simulationService.snapshot(activeGenerativeAiSimulation);
        var generativeAiResult = new ExamController.ExamResult(60, 60, 42, true, 60, false);
        simulationService.complete(activeGenerativeAiSimulation, generativeAiResult,
                new ExamSimulationService.Snapshot(generativeAiSnapshot.questions(),
                        activeGenerativeAiSimulation.startedAt(), generativeAiSnapshot.answers()));
        var generativeAiCertificate = simulationController.downloadCertificate(
                generativeAiSimulationId, generativeAiAuthentication);
        Assertions.assertEquals(HttpStatus.OK, generativeAiCertificate.getStatusCode());
        Assertions.assertTrue(generativeAiCertificate.getBody().contains(
                "RKS-CGAS-" + generativeAiSimulationId));
    }

    @Test
    void passedLearnersReceiveTheSuppliedCertificateHtmlUnchanged() throws Exception {
        jdbcTemplate.update("UPDATE users SET first_name = ?, last_name = ? WHERE username = ?",
                "Alex", "Morgan", "datatest@rankisa.in");
        String source = Files.readString(
                Path.of("src", "main", "resources", "certificates", "rankisa_certificate.html"));
        String rendered = certificateTemplateService.render(
                "Alex Morgan", "Certified AI Professional (CAP) – Advanced Level", "RKS-CAP-1234");
        String sourceWithoutInitialization = source.replace(
                "const params = new URLSearchParams(location.search);", "");
        String renderedWithoutInitialization = rendered.replaceFirst(
                "const params = new URLSearchParams\\(\"[^\"]*\"\\);", "");
        Assertions.assertEquals(sourceWithoutInitialization, renderedWithoutInitialization);
        Assertions.assertTrue(rendered.contains(
                "const params = new URLSearchParams(\"name=Alex+Morgan&course=Certified+AI+Professional+%28CAP%29+%E2%80%93+Advanced+Level&date="));
        Assertions.assertTrue(rendered.contains("&id=RKS-CAP-1234\");"));

        MockHttpSession session = new MockHttpSession();
        session.setAttribute("result:CAP", new ExamController.ExamResult(42, 60, 42, true, 60, false));
        var authentication = new UsernamePasswordAuthenticationToken(
                "datatest@rankisa.in", "n/a", AuthorityUtils.createAuthorityList("ROLE_USER"));
        var response = examController.downloadCertificate("CAP", session, authentication);
        Assertions.assertEquals(HttpStatus.OK, response.getStatusCode());
        Assertions.assertEquals("text/html", response.getHeaders().getContentType().getType() + "/"
                + response.getHeaders().getContentType().getSubtype());
        Assertions.assertTrue(response.getBody().contains("name=Alex+Morgan"));
        Assertions.assertTrue(response.getHeaders().getFirst("Content-Disposition").contains(".html"));

        session.setAttribute("result:CAP",
                new ExamController.ExamResult(41, 60, 42, false, 60, false));
        Assertions.assertEquals(HttpStatus.NOT_FOUND,
                examController.downloadCertificate("CAP", session, authentication).getStatusCode());
    }

    @Test
    void registrationStoresFirstAndLastNames() {
        String email = "name-registration-test@example.com";
        if (userDetailsManager.userExists(email)) {
            userDetailsManager.deleteUser(email);
        }

        try {
            Assertions.assertTrue(userAccountService.register(
                    " Ada ", " Lovelace ", email, "registration-test-pass"));
            Assertions.assertEquals("Ada Lovelace", userAccountService.fullName(email));
            Assertions.assertEquals("Ada", jdbcTemplate.queryForObject(
                    "SELECT first_name FROM users WHERE username = ?", String.class, email));
            userAccountService.updateName(email, "Grace", "Hopper");
            Assertions.assertEquals("Grace Hopper", userAccountService.fullName(email));
        } finally {
            if (userDetailsManager.userExists(email)) {
                userDetailsManager.deleteUser(email);
            }
        }
    }

    @Test
    void successfulRegistrationSendsPersonalizedWelcomeEmail() {
        String email = "welcome-email-test@example.com";
        if (userDetailsManager.userExists(email)) {
            userDetailsManager.deleteUser(email);
        }

        try {
            var model = new org.springframework.ui.ExtendedModelMap();
            Assertions.assertEquals("redirect:/login?registered",
                    accountController.register("Ada", "Lovelace", email,
                            "welcome-test-pass", "welcome-test-pass", model));
            verify(emailService).sendWelcome(email, "Ada");
            verify(emailService).notifyNewAccount("Ada", "Lovelace", email);
        } finally {
            if (userDetailsManager.userExists(email)) {
                userDetailsManager.deleteUser(email);
            }
        }
    }

    @Test
    void completedExamKeepsTheScoreAndDate() {
        String email = "attempt-history-" + java.util.UUID.randomUUID() + "@example.com";
        if (userDetailsManager.userExists(email)) {
            userDetailsManager.deleteUser(email);
        }
        userDetailsManager.createUser(User.withUsername(email)
                .password(passwordEncoder.encode("attempt-history-password"))
                .authorities("ROLE_USER")
                .build());
        try {
            examAttemptService.completeAttempt(email, "CAA", false, 30, 60);
            examAttemptService.completeAttempt(email, "CAA", true, 50, 60);
            var results = examAttemptService.results(email, "CAA");
            Assertions.assertEquals(2, results.size());
            Assertions.assertEquals(50, results.getFirst().score());
            Assertions.assertEquals(60, results.getFirst().total());
            Assertions.assertTrue(results.getFirst().passed());
            Assertions.assertEquals(83, results.getFirst().percent());
            Assertions.assertFalse(results.getFirst().completedOnLabel().isBlank());
            Assertions.assertEquals(30, results.get(1).score());
            Assertions.assertFalse(results.get(1).passed());

            var model = new org.springframework.ui.ExtendedModelMap();
            accountController.dashboard(new UsernamePasswordAuthenticationToken(
                    email, "n/a", AuthorityUtils.createAuthorityList("ROLE_USER")),
                    new MockHttpSession(), model);
            var history = ((java.util.List<?>) model.getAttribute("exams")).stream()
                    .map(com.example.rankisa.controller.AccountController.LearnerExam.class::cast)
                    .filter(exam -> exam.code().equals("CAA"))
                    .findFirst()
                    .orElseThrow()
                    .attemptHistory();
            Assertions.assertEquals(2, history.size());
            Assertions.assertEquals(50, history.getFirst().score());
        } finally {
            jdbcTemplate.update("DELETE FROM exam_attempt_results WHERE username = ?", email);
            jdbcTemplate.update("DELETE FROM exam_attempts WHERE username = ?", email);
            if (userDetailsManager.userExists(email)) {
                userDetailsManager.deleteUser(email);
            }
        }
    }

    @Test
    void forgottenPasswordCanBeResetFromTheEmailedLink() {
        String email = "reset-password-test@example.com";
        if (userDetailsManager.userExists(email)) {
            userDetailsManager.deleteUser(email);
        }

        try {
            Assertions.assertTrue(userAccountService.register("Ada", "Lovelace", email, "old-password-123"));
            var model = new org.springframework.ui.ExtendedModelMap();
            Assertions.assertEquals("redirect:/forgot-password?sent",
                    accountController.forgotPassword(email, model));
            var resetUrl = org.mockito.ArgumentCaptor.forClass(String.class);
            verify(emailService).sendPasswordReset(eq(email), eq("Ada"), resetUrl.capture());
            String token = resetUrl.getValue().substring(resetUrl.getValue().indexOf("token=") + "token=".length());
            Assertions.assertTrue(resetUrl.getValue().startsWith("https://rankisa.example/reset-password?token="));

            Assertions.assertEquals("redirect:/login?passwordReset",
                    accountController.resetPassword(token, "new-password-123", "new-password-123", model));
            Assertions.assertTrue(passwordEncoder.matches("new-password-123",
                    userDetailsManager.loadUserByUsername(email).getPassword()));
            Assertions.assertEquals("reset-password",
                    accountController.resetPassword(token, "another-password-1", "another-password-1", model));

            var missing = new org.springframework.ui.ExtendedModelMap();
            Assertions.assertEquals("redirect:/forgot-password?sent",
                    accountController.forgotPassword("missing-reset@example.com", missing));
            verify(emailService, never()).sendPasswordReset(eq("missing-reset@example.com"), anyString(), anyString());
        } finally {
            if (userDetailsManager.userExists(email)) {
                userDetailsManager.deleteUser(email);
            }
        }
    }

    @Test
    void requiresPaymentOrADiscountCodeBeforeTheExamCanStart() {
        String email = "checkout-test@example.com";
        jdbcTemplate.update("DELETE FROM exam_access WHERE username = ?", email);
        jdbcTemplate.update("DELETE FROM discount_codes WHERE code IN ('FULLTEST100', 'HALFTEST50')");
        if (userDetailsManager.userExists(email)) {
            userDetailsManager.deleteUser(email);
        }
        userDetailsManager.createUser(User.withUsername(email)
                .password(passwordEncoder.encode("checkout-test-pass"))
                .authorities("ROLE_USER")
                .build());

        var authentication = new UsernamePasswordAuthenticationToken(
                email, "n/a", AuthorityUtils.createAuthorityList("ROLE_USER"));
        Assertions.assertFalse(examAccessService.hasAccess(email, "CAP"));
        Assertions.assertEquals("redirect:/dashboard?paymentRequired=CAP",
                examController.startExam("CAP", new MockHttpSession(), authentication));

        examAccessService.createDiscountCode("FULLTEST100", 100, 1);
        var unlocked = examAccessService.applyCode(email, "CAP", "fulltest100");
        Assertions.assertTrue(unlocked.unlocked());
        Assertions.assertEquals(0, unlocked.amountDue());
        Assertions.assertEquals("redirect:/exam/CAP", examController.startExam("CAP", new MockHttpSession(), authentication));

        jdbcTemplate.update("DELETE FROM exam_access WHERE username = ?", email);
        examAccessService.createDiscountCode("HALFTEST50", 50, null);
        var partial = examAccessService.applyCode(email, "CAP", "HALFTEST50");
        Assertions.assertFalse(partial.unlocked());
        Assertions.assertEquals(examAccessService.feeRupees("CAP") * 50 / 100, partial.amountDue());
        var payment = paymentService.initiate(email, "CAP");
        Assertions.assertEquals("MOCK", payment.provider());
        Assertions.assertTrue(payment.pending());
        Assertions.assertEquals(examAccessService.feeRupees("CAP") * 50 / 100, payment.amountRupees());
        Assertions.assertFalse(examAccessService.hasAccess(email, "CAP"));
        Assertions.assertEquals("redirect:/dashboard?paymentRequired=CAP",
                examController.startExam("CAP", new MockHttpSession(), authentication));
        paymentService.complete(payment.transactionId(), "MOCK-" + payment.transactionId());
        Assertions.assertTrue(examAccessService.hasAccess(email, "CAP"));
        Assertions.assertEquals("PAID", paymentService.requirePayment(payment.transactionId()).status());
        Assertions.assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT redemption_count FROM discount_codes WHERE code = 'FULLTEST100'", Integer.class));
        Assertions.assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT redemption_count FROM discount_codes WHERE code = 'HALFTEST50'", Integer.class));

        jdbcTemplate.update("DELETE FROM exam_access WHERE username = ?", email);
        jdbcTemplate.update("DELETE FROM discount_codes WHERE code IN ('FULLTEST100', 'HALFTEST50')");
        userDetailsManager.deleteUser(email);
    }

    @Test
    void paidLearnerGetsTwoAttemptsAndCanRetryAfterFailing() {
        String email = "attempts-test@example.com";
        String discountCode = "ATTEMPT2TEST";
        jdbcTemplate.update("DELETE FROM exam_attempts WHERE username = ?", email);
        jdbcTemplate.update("DELETE FROM exam_access WHERE username = ?", email);
        jdbcTemplate.update("DELETE FROM discount_codes WHERE code = ?", discountCode);
        if (userDetailsManager.userExists(email)) {
            userDetailsManager.deleteUser(email);
        }
        userDetailsManager.createUser(User.withUsername(email)
                .password(passwordEncoder.encode("attempt-test-password"))
                .authorities("ROLE_USER")
                .build());
        examAccessService.createDiscountCode(discountCode, 100, 1);
        examAccessService.applyCode(email, "CAA", discountCode);
        var usersModel = new org.springframework.ui.ExtendedModelMap();
        adminController.users(usersModel);
        var attemptOptions = ((java.util.List<?>) usersModel.getAttribute("users")).stream()
                .map(AdminController.AdminUser.class::cast)
                .filter(user -> user.email().equals(email))
                .findFirst()
                .orElseThrow()
                .attemptOptions();
        Assertions.assertEquals(java.util.List.of("CAA"),
                attemptOptions.stream().map(AdminController.AttemptOption::examCode).toList());
        var authentication = new UsernamePasswordAuthenticationToken(
                email, "n/a", AuthorityUtils.createAuthorityList("ROLE_USER"));
        var session = new MockHttpSession();

        try {
            Assertions.assertEquals(2, examAttemptService.status(email, "CAA").attemptsRemaining());
            Assertions.assertEquals("redirect:/exam/CAA", examController.startExam("CAA", session, authentication));
            Assertions.assertEquals("result", examController.submit(
                    "CAA", Map.of(), session, authentication, new org.springframework.ui.ExtendedModelMap()));
            Assertions.assertEquals(1, examAttemptService.status(email, "CAA").attemptsRemaining());
            Assertions.assertFalse(examAttemptService.status(email, "CAA").passed());

            Assertions.assertEquals("redirect:/admin/users", adminController.updateAttemptLimit(email, "CAA", 3,
                    new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap()));
            Assertions.assertEquals(3, examAttemptService.status(email, "CAA").maxAttempts());
            Assertions.assertEquals(2, examAttemptService.status(email, "CAA").attemptsRemaining());
            Assertions.assertEquals("redirect:/admin/users", adminController.updateAttemptLimit(email, "CAA", 2,
                    new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap()));
            Assertions.assertEquals(1, examAttemptService.status(email, "CAA").attemptsRemaining());

            Assertions.assertEquals("redirect:/exam/CAA", examController.startExam("CAA", session, authentication));
            Assertions.assertEquals("exam", examController.exam(
                    "CAA", session, new org.springframework.ui.ExtendedModelMap(), authentication));
            Assertions.assertEquals("result", examController.submit(
                    "CAA", Map.of(), session, authentication, new org.springframework.ui.ExtendedModelMap()));
            Assertions.assertEquals(0, examAttemptService.status(email, "CAA").attemptsRemaining());
            Assertions.assertEquals("redirect:/dashboard?attemptsExhausted=CAA",
                    examController.startExam("CAA", session, authentication));

            Assertions.assertEquals("redirect:/admin/users", adminController.updateAttemptLimit(email, "CAA", 3,
                    new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap()));
            Assertions.assertEquals("redirect:/exam/CAA", examController.startExam("CAA", session, authentication));
            Assertions.assertEquals("result", examController.submit(
                    "CAA", Map.of(), session, authentication, new org.springframework.ui.ExtendedModelMap()));
            Assertions.assertEquals(3, examAttemptService.status(email, "CAA").attemptsUsed());
            Assertions.assertEquals(0, examAttemptService.status(email, "CAA").attemptsRemaining());
            var redirectAttributes = new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap();
            adminController.updateAttemptLimit(email, "CAA", 2, redirectAttributes);
            Assertions.assertTrue(redirectAttributes.getFlashAttributes().containsKey("attemptLimitError"));
        } finally {
            jdbcTemplate.update("DELETE FROM exam_attempts WHERE username = ?", email);
            jdbcTemplate.update("DELETE FROM exam_access WHERE username = ?", email);
            jdbcTemplate.update("DELETE FROM discount_codes WHERE code = ?", discountCode);
            userDetailsManager.deleteUser(email);
        }
    }

    @Test
    void internalNonAdminAccountCanBeDeletedPermanently() {
        String email = "internal-delete-test@rankisa.in";
        String externalEmail = "external-delete-test@example.com";
        if (userDetailsManager.userExists(email)) {
            userDetailsManager.deleteUser(email);
        }
        if (userDetailsManager.userExists(externalEmail)) {
            userDetailsManager.deleteUser(externalEmail);
        }
        userDetailsManager.createUser(User.withUsername(email)
                .password(passwordEncoder.encode("internal-delete-pass"))
                .authorities("ROLE_USER")
                .build());
        userDetailsManager.createUser(User.withUsername(externalEmail)
                .password(passwordEncoder.encode("external-delete-pass"))
                .authorities("ROLE_USER")
                .build());
        jdbcTemplate.update("UPDATE users SET account_type = 'INTERNAL' WHERE username = ?", email);
        jdbcTemplate.update("UPDATE users SET account_type = 'EXTERNAL' WHERE username = ?", externalEmail);
        jdbcTemplate.update(
                "INSERT INTO exam_access (username, exam_code, status, amount_due, created_at) VALUES (?, 'CAA', 'PAID', 0, ?)",
                email, System.currentTimeMillis());

        try {
            Assertions.assertEquals("redirect:/admin/users?deleted", adminController.deleteInternalLearner(
                    email, new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap()));
            Assertions.assertFalse(userDetailsManager.userExists(email));
            Assertions.assertEquals(0, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM exam_access WHERE username = ?", Integer.class, email));

            var externalRedirect = new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap();
            Assertions.assertEquals("redirect:/admin/users",
                    adminController.deleteInternalLearner(externalEmail, externalRedirect));
            Assertions.assertTrue(externalRedirect.getFlashAttributes().containsKey("accountDeleteError"));
            Assertions.assertTrue(userDetailsManager.userExists(externalEmail));

            var adminRedirect = new org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap();
            Assertions.assertEquals("redirect:/admin/users",
                    adminController.deleteInternalLearner("admin@rankisa.in", adminRedirect));
            Assertions.assertTrue(adminRedirect.getFlashAttributes().containsKey("accountDeleteError"));
            Assertions.assertTrue(userDetailsManager.userExists("admin@rankisa.in"));
        } finally {
            jdbcTemplate.update("DELETE FROM exam_access WHERE username IN (?, ?)", email, externalEmail);
            if (userDetailsManager.userExists(email)) {
                userDetailsManager.deleteUser(email);
            }
            if (userDetailsManager.userExists(externalEmail)) {
                userDetailsManager.deleteUser(externalEmail);
            }
        }
    }

}
