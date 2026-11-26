package com.example.rankisa;

import com.example.rankisa.ExamController.ExamResult;
import com.example.rankisa.ExamSimulationService.ExamSimulation;
import com.example.rankisa.ExamSimulationService.Snapshot;
import com.example.rankisa.QuestionBankService.Question;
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
    private static final long DURATION_MILLIS = 90 * 60 * 1000L;

    private final ExamSimulationService simulationService;

    public ExamSimulationController(ExamSimulationService simulationService) {
        this.simulationService = simulationService;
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
            model.addAttribute("result", simulationService.result(simulation));
            model.addAttribute("examTitle", "AI Engineer");
            return "result";
        }

        Snapshot snapshot = simulationService.snapshot(simulation);
        model.addAttribute("questions", snapshot.questions());
        model.addAttribute("startedAt", snapshot.startedAt());
        model.addAttribute("durationMillis", DURATION_MILLIS);
        model.addAttribute("examTitle", "AI Engineer");
        model.addAttribute("passPercent", 70);
        model.addAttribute("passingScore", (int) Math.ceil(snapshot.questions().size() * 0.70));
        model.addAttribute("selectedAnswers", snapshot.answers());
        model.addAttribute("submitAction", "/simulation/" + simulation.id() + "/submit");
        return "exam";
    }

    @PostMapping("/simulation/{id}/submit")
    public String submit(@PathVariable long id, @RequestParam Map<String, String> submitted,
                         org.springframework.security.core.Authentication authentication, Model model) {
        ExamSimulation simulation = simulationService.findForLearner(id, authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("Exam simulation not found for this learner."));
        if ("COMPLETED".equals(simulation.status())) {
            model.addAttribute("result", simulationService.result(simulation));
            model.addAttribute("examTitle", "AI Engineer");
            return "result";
        }
        Snapshot snapshot = simulationService.snapshot(simulation);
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
        int passingScore = (int) Math.ceil(questions.size() * 0.70);
        boolean timeExpired = System.currentTimeMillis() - snapshot.startedAt() >= DURATION_MILLIS;
        ExamResult result = new ExamResult(score, questions.size(), passingScore, score >= passingScore,
                answered, timeExpired);
        simulationService.complete(simulation, result,
                new Snapshot(questions, snapshot.startedAt(), selectedAnswers));
        model.addAttribute("result", result);
        model.addAttribute("examTitle", "AI Engineer");
        return "result";
    }
}
