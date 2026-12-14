package com.example.rankisa.controller;

import com.example.rankisa.catalog.CertificationCatalog;
import com.example.rankisa.catalog.CertificationCatalog.Certification;
import com.example.rankisa.service.CertificateTemplateService;
import com.example.rankisa.service.CredentialService;
import com.example.rankisa.service.ExamAccessService;
import com.example.rankisa.service.ExamAttemptService;
import com.example.rankisa.service.QuestionBankService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.nio.charset.StandardCharsets;

@Controller
public class ExamController {
    private static final int PRACTICE_QUESTION_COUNT = 15;
    private final QuestionBankService questionBankService;
    private final ExamAccessService examAccessService;
    private final ExamAttemptService examAttemptService;
    private final CertificationCatalog catalog;
    private final CertificateTemplateService certificateTemplateService;
    private final CredentialService credentialService;

    public ExamController(QuestionBankService questionBankService, ExamAccessService examAccessService,
                          ExamAttemptService examAttemptService,
                          CertificationCatalog catalog, CertificateTemplateService certificateTemplateService,
                          CredentialService credentialService) {
        this.questionBankService = questionBankService;
        this.examAccessService = examAccessService;
        this.examAttemptService = examAttemptService;
        this.catalog = catalog;
        this.certificateTemplateService = certificateTemplateService;
        this.credentialService = credentialService;
    }

    @GetMapping("/exam/{code}")
    public String exam(@PathVariable String code, HttpSession session, Model model, Authentication authentication) {
        Certification certification = catalog.require(code);
        ExamResult result = (ExamResult) session.getAttribute(resultKey(certification.code()));
        if (result != null) {
            return showResult(certification, result, false, authentication, model);
        }

        SessionExam sessionExam = (SessionExam) session.getAttribute(examKey(certification.code()));
        if (sessionExam == null) {
            return "redirect:/dashboard";
        }
        return showExam(certification, sessionExam, false, model);
    }

    @GetMapping("/practice/{code}")
    public String practiceExam(@PathVariable String code, HttpSession session, Model model,
                               Authentication authentication) {
        Certification certification = catalog.require(code);
        ExamResult result = (ExamResult) session.getAttribute(practiceResultKey(certification.code()));
        if (result != null) {
            return showResult(certification, result, true, authentication, model);
        }
        SessionExam sessionExam = (SessionExam) session.getAttribute(practiceExamKey(certification.code()));
        if (sessionExam == null) {
            return "redirect:/dashboard";
        }
        return showExam(certification, sessionExam, true, model);
    }

    @PostMapping("/practice/{code}/start")
    public String startPractice(@PathVariable String code, HttpSession session) {
        Certification certification = catalog.require(code);
        session.removeAttribute(practiceResultKey(certification.code()));
        session.setAttribute(practiceExamKey(certification.code()), createPracticeExam(certification));
        return "redirect:/practice/" + certification.code();
    }

    private String showExam(Certification certification, SessionExam sessionExam, boolean practice, Model model) {
        model.addAttribute("questions", sessionExam.questions());
        model.addAttribute("startedAt", sessionExam.startedAt());
        model.addAttribute("durationMillis", sessionExam.durationMillis());
        model.addAttribute("durationMinutes", sessionExam.durationMillis() / 60_000L);
        model.addAttribute("examTitle", certification.title());
        model.addAttribute("examLevel", certification.levelLabel());
        model.addAttribute("passPercent", certification.passPercent());
        model.addAttribute("passingScore", sessionExam.passingScore());
        model.addAttribute("isPractice", practice);
        model.addAttribute("submitAction", (practice ? "/practice/" : "/exam/")
                + certification.code() + "/submit");
        return "exam";
    }

    @PostMapping("/exam/{code}/start")
    public String startExam(@PathVariable String code, HttpSession session, Authentication authentication) {
        Certification certification = catalog.require(code);
        ExamResult existingResult = (ExamResult) session.getAttribute(resultKey(certification.code()));
        if (existingResult != null && existingResult.passed()) {
            return "redirect:/exam/" + certification.code();
        }
        if (existingResult != null) {
            session.removeAttribute(resultKey(certification.code()));
            session.removeAttribute(examKey(certification.code()));
        }
        ExamAttemptService.AttemptStatus attempts =
                examAttemptService.status(authentication.getName(), certification.code());
        if (attempts.passed()) {
            return "redirect:/dashboard?alreadyPassed=" + certification.code();
        }
        if (attempts.attemptsRemaining() == 0) {
            return "redirect:/dashboard?attemptsExhausted=" + certification.code();
        }
        if (session.getAttribute(examKey(certification.code())) == null) {
            if (!examAccessService.hasAccess(authentication.getName(), certification.code())) {
                return "redirect:/dashboard?paymentRequired=" + certification.code();
            }
            session.setAttribute(examKey(certification.code()), createExam(certification));
        }
        return "redirect:/exam/" + certification.code();
    }

    @PostMapping("/exam/{code}/submit")
    public String submit(@PathVariable String code, @RequestParam Map<String, String> submitted, HttpSession session,
                         Authentication authentication, Model model) {
        return submitExam(code, submitted, session, authentication, model, false);
    }

    @PostMapping("/practice/{code}/submit")
    public String submitPractice(@PathVariable String code, @RequestParam Map<String, String> submitted,
                                 HttpSession session, Authentication authentication, Model model) {
        return submitExam(code, submitted, session, authentication, model, true);
    }

    private String submitExam(String code, Map<String, String> submitted, HttpSession session,
                              Authentication authentication, Model model, boolean practice) {
        Certification certification = catalog.require(code);
        String resultAttribute = practice ? practiceResultKey(certification.code()) : resultKey(certification.code());
        String examAttribute = practice ? practiceExamKey(certification.code()) : examKey(certification.code());
        ExamResult existingResult = (ExamResult) session.getAttribute(resultAttribute);
        if (existingResult != null) {
            return showResult(certification, existingResult, practice, authentication, model);
        }

        SessionExam sessionExam = (SessionExam) session.getAttribute(examAttribute);
        if (sessionExam == null) {
            return "redirect:/dashboard";
        }

        int score = 0;
        int answered = 0;
        for (int i = 0; i < sessionExam.questions().size(); i++) {
            String answer = submitted.get("answer[" + i + "]");
            if (answer != null) {
                try {
                    int selected = Integer.parseInt(answer);
                    if (selected >= 0 && selected < sessionExam.questions().get(i).options().size()) {
                        answered++;
                        if (selected == sessionExam.questions().get(i).correctIndex()) {
                            score++;
                        }
                    }
                } catch (NumberFormatException ignored) {
                    // Invalid submitted values are treated as unanswered.
                }
            }
        }

        int total = sessionExam.questions().size();
        boolean timeExpired = System.currentTimeMillis() - sessionExam.startedAt() >= sessionExam.durationMillis();
        ExamResult result = new ExamResult(score, total, sessionExam.passingScore(), score >= sessionExam.passingScore(),
                answered, timeExpired);
        if (!practice) {
            examAttemptService.completeAttempt(authentication.getName(), certification.code(), result.passed(),
                    score, total);
        }
        session.setAttribute(resultAttribute, result);
        return showResult(certification, result, practice, authentication, model);
    }

    private String showResult(Certification certification, ExamResult result, boolean practice,
                              Authentication authentication, Model model) {
        model.addAttribute("result", result);
        model.addAttribute("examTitle", certification.title());
        model.addAttribute("isPractice", practice);
        if (!practice) {
            model.addAttribute("certificateUrl", "/exam/" + certification.code() + "/certificate");
        }
        if (!practice && result.passed() && authentication != null) {
            CredentialService.Share share = credentialService.share(authentication.getName(), certification.code());
            model.addAttribute("certificateId", share.certificateId());
            model.addAttribute("credentialUrl", share.publicUrl());
            model.addAttribute("linkedInUrl", share.linkedInUrl());
            model.addAttribute("credentialExpiresOn", share.expiresOnLabel());
        }
        return "result";
    }

    @GetMapping("/exam/{code}/certificate")
    public ResponseEntity<String> downloadCertificate(@PathVariable String code, HttpSession session,
                                                       Authentication authentication) {
        Certification certification = catalog.require(code);
        ExamResult result = (ExamResult) session.getAttribute(resultKey(certification.code()));
        if (result == null || !result.passed()) {
            return ResponseEntity.notFound().build();
        }
        CredentialService.Share share = credentialService.share(authentication.getName(), certification.code());
        String certificate = certificateTemplateService.render(
                share.holderName(), certification.title(), share.certificateId(), share.issuedOn());
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"rankisa-" + certification.code().toLowerCase(Locale.ROOT)
                                + "-certificate.html\"")
                .body(certificate);
    }

    public static boolean inProgress(HttpSession session, String examCode) {
        return session.getAttribute(examKey(examCode)) != null && session.getAttribute(resultKey(examCode)) == null;
    }

    public static boolean submitted(HttpSession session, String examCode) {
        ExamResult result = (ExamResult) session.getAttribute(resultKey(examCode));
        return result != null && result.passed();
    }

    private SessionExam createExam(Certification certification) {
        return createExam(certification, questionBankService.questions(certification.code()));
    }

    private SessionExam createPracticeExam(Certification certification) {
        List<QuestionBankService.Question> questions =
                new ArrayList<>(questionBankService.questions(certification.code()));
        Collections.shuffle(questions);
        return createExam(certification, questions.subList(0, Math.min(PRACTICE_QUESTION_COUNT, questions.size())));
    }

    private SessionExam createExam(Certification certification, List<QuestionBankService.Question> questionBank) {
        List<QuestionBankService.Question> questions = new ArrayList<>(questionBank);
        Collections.shuffle(questions);
        List<QuestionBankService.Question> randomized = new ArrayList<>(questions.size());
        for (QuestionBankService.Question question : questions) {
            List<String> options = new ArrayList<>(question.options());
            String correctAnswer = options.get(question.correctIndex());
            Collections.shuffle(options);
            randomized.add(new QuestionBankService.Question(question.topic(), question.level(), question.prompt(), options,
                    options.indexOf(correctAnswer)));
        }
        int passingScore = certification.passingScore(randomized.size());
        return new SessionExam(List.copyOf(randomized), System.currentTimeMillis(), passingScore, certification.durationMillis());
    }

    private static String examKey(String examCode) {
        return "exam:" + examCode;
    }

    private static String resultKey(String examCode) {
        return "result:" + examCode;
    }

    private static String practiceExamKey(String examCode) {
        return "practice-exam:" + examCode;
    }

    private static String practiceResultKey(String examCode) {
        return "practice-result:" + examCode;
    }

    public record SessionExam(List<QuestionBankService.Question> questions, long startedAt, int passingScore,
                              long durationMillis) {}

    public record ExamResult(int score, int total, int passingScore, boolean passed, int answered, boolean timeExpired) {}
}
