package com.example.rankisa.controller;

import com.example.rankisa.catalog.CertificationCatalog;
import com.example.rankisa.controller.ExamController.ExamResult;
import com.example.rankisa.service.CertificateTemplateService;
import com.example.rankisa.service.ExamSimulationService;
import com.example.rankisa.service.UserAccountService;
import com.example.rankisa.service.ExamSimulationService.ExamSimulation;
import com.example.rankisa.service.ExamSimulationService.Snapshot;
import com.example.rankisa.service.QuestionBankService.Question;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.Collections;

@Controller
public class ExamSimulationController {
    private final ExamSimulationService simulationService;
    private final CertificateTemplateService certificateTemplateService;
    private final UserAccountService userAccountService;
    private final CertificationCatalog certificationCatalog;

    public ExamSimulationController(ExamSimulationService simulationService,
                                    CertificateTemplateService certificateTemplateService,
                                    UserAccountService userAccountService,
                                    CertificationCatalog certificationCatalog) {
        this.simulationService = simulationService;
        this.certificateTemplateService = certificateTemplateService;
        this.userAccountService = userAccountService;
        this.certificationCatalog = certificationCatalog;
    }

    @PostMapping("/simulation/{id}/start")
    public String start(@PathVariable long id, org.springframework.security.core.Authentication authentication) {
        ExamSimulation simulation = simulationService.startOrResume(id, authentication.getName());
        return "redirect:/simulation/" + simulation.id();
    }

    @GetMapping("/simulation/{id}")
    public String exam(@PathVariable long id, org.springframework.security.core.Authentication authentication,
                       Model model) {
        ExamSimulation simulation = simulationService.findForLearner(id, authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("Exam simulation not found for this learner."));
        if ("READY".equals(simulation.status())) {
            return "redirect:/dashboard";
        }
        if ("COMPLETED".equals(simulation.status())) {
            var certification = certificationCatalog.require(simulation.examCode());
            model.addAttribute("result", simulationService.result(simulation));
            model.addAttribute("examTitle", certification.title());
            model.addAttribute("certificateUrl", "/simulation/" + simulation.id() + "/certificate");
            return "result";
        }

        Snapshot snapshot = simulationService.snapshot(simulation);
        var certification = certificationCatalog.require(simulation.examCode());
        model.addAttribute("questions", snapshot.questions());
        model.addAttribute("startedAt", snapshot.startedAt());
        model.addAttribute("durationMillis", certification.durationMillis());
        model.addAttribute("examTitle", certification.title());
        model.addAttribute("examLevel", certification.levelLabel());
        model.addAttribute("passPercent", certification.passPercent());
        model.addAttribute("passingScore", certification.passingScore(snapshot.questions().size()));
        model.addAttribute("selectedAnswers", snapshot.answers());
        model.addAttribute("submitAction", "/simulation/" + simulation.id() + "/submit");
        return "exam";
    }

    @GetMapping("/simulation/{id}/certificate")
    public ResponseEntity<String> downloadCertificate(@PathVariable long id,
                                                       org.springframework.security.core.Authentication authentication) {
        ExamSimulation simulation = simulationService.findForLearner(id, authentication.getName()).orElse(null);
        if (simulation == null || !"COMPLETED".equals(simulation.status())) {
            return ResponseEntity.notFound().build();
        }
        ExamResult result = simulationService.result(simulation);
        var certification = certificationCatalog.require(simulation.examCode());
        if (!result.passed()) {
            return ResponseEntity.notFound().build();
        }
        String certificate = certificateTemplateService.render(
                userAccountService.fullName(authentication.getName()), certification.title(),
                "RKS-" + certification.code() + "-" + simulation.id());
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "html", java.nio.charset.StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"rankisa-" + certification.code().toLowerCase(java.util.Locale.ROOT)
                                + "-certificate.html\"")
                .body(certificate);
    }

    @PostMapping("/simulation/{id}/submit")
    public String submit(@PathVariable long id, @RequestParam Map<String, String> submitted,
                         org.springframework.security.core.Authentication authentication, Model model) {
        ExamSimulation simulation = simulationService.findForLearner(id, authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("Exam simulation not found for this learner."));
        if ("COMPLETED".equals(simulation.status())) {
            var certification = certificationCatalog.require(simulation.examCode());
            model.addAttribute("result", simulationService.result(simulation));
            model.addAttribute("examTitle", certification.title());
            model.addAttribute("certificateUrl", "/simulation/" + simulation.id() + "/certificate");
            return "result";
        }
        Snapshot snapshot = simulationService.snapshot(simulation);
        var certification = certificationCatalog.require(simulation.examCode());
        int score = 0;
        int answered = 0;
        List<Question> questions = snapshot.questions();
        List<Integer> selectedAnswers = new ArrayList<>(Collections.nCopies(questions.size(), null));
        for (int i = 0; i < questions.size(); i++) {
            String answer = submitted.get("answer[" + i + "]");
            if (answer != null) {
                try {
                    int selected = Integer.parseInt(answer);
                    if (selected >= 0 && selected < questions.get(i).options().size()) {
                        selectedAnswers.set(i, selected);
                        answered++;
                        if (selected == questions.get(i).correctIndex()) {
                            score++;
                        }
                    }
                } catch (NumberFormatException ignored) {
                    // Invalid submitted values are treated as unanswered.
                }
            }
        }
        int passingScore = certification.passingScore(questions.size());
        boolean timeExpired = System.currentTimeMillis() - snapshot.startedAt() >= certification.durationMillis();
        ExamResult result = new ExamResult(score, questions.size(), passingScore, score >= passingScore,
                answered, timeExpired);
        simulationService.complete(simulation, result,
                new Snapshot(questions, snapshot.startedAt(), selectedAnswers));
        model.addAttribute("result", result);
        model.addAttribute("examTitle", certification.title());
        model.addAttribute("certificateUrl", "/simulation/" + simulation.id() + "/certificate");
        return "result";
    }
}
