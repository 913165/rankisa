package com.example.rankisa;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Controller
public class ExamController {
    private static final String EXAM_SESSION_KEY = "professionalAiExam";
    private static final String RESULT_SESSION_KEY = "professionalAiExamResult";
    private static final int PASSING_SCORE = 42;
    private static final long DURATION_MILLIS = 90 * 60 * 1000L;

    private final QuestionBankService questionBankService;

    public ExamController(QuestionBankService questionBankService) {
        this.questionBankService = questionBankService;
    }

    @GetMapping("/")
    public String exam(HttpSession session, Model model) {
        ExamResult result = (ExamResult) session.getAttribute(RESULT_SESSION_KEY);
        if (result != null) {
            model.addAttribute("result", result);
            return "result";
        }

        SessionExam sessionExam = (SessionExam) session.getAttribute(EXAM_SESSION_KEY);
        if (sessionExam == null) {
            return "redirect:/dashboard";
        }
        model.addAttribute("questions", sessionExam.questions());
        model.addAttribute("startedAt", sessionExam.startedAt());
        model.addAttribute("durationMillis", DURATION_MILLIS);
        model.addAttribute("examTitle", "AI Engineer");
        model.addAttribute("passPercent", 70);
        model.addAttribute("passingScore", PASSING_SCORE);
        model.addAttribute("submitAction", "/submit");
        return "exam";
    }

    @PostMapping("/exam/start")
    public String startExam(HttpSession session) {
        if (session.getAttribute(RESULT_SESSION_KEY) != null) {
            return "redirect:/";
        }
        if (session.getAttribute(EXAM_SESSION_KEY) == null) {
            session.setAttribute(EXAM_SESSION_KEY, createExam());
        }
        return "redirect:/";
    }

    @PostMapping("/submit")
    public String submit(@RequestParam Map<String, String> submitted, HttpSession session, Model model) {
        ExamResult existingResult = (ExamResult) session.getAttribute(RESULT_SESSION_KEY);
        if (existingResult != null) {
            model.addAttribute("result", existingResult);
            return "result";
        }

        SessionExam sessionExam = (SessionExam) session.getAttribute(EXAM_SESSION_KEY);
        if (sessionExam == null) {
            return "redirect:/";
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
        boolean timeExpired = System.currentTimeMillis() - sessionExam.startedAt() >= DURATION_MILLIS;
        ExamResult result = new ExamResult(score, total, PASSING_SCORE, score >= PASSING_SCORE, answered, timeExpired);
        session.setAttribute(RESULT_SESSION_KEY, result);
        model.addAttribute("result", result);
        return "result";
    }

    private SessionExam createExam() {
        List<QuestionBankService.Question> questions = new ArrayList<>(questionBankService.questions());
        Collections.shuffle(questions);
        List<QuestionBankService.Question> randomized = new ArrayList<>(questions.size());
        for (QuestionBankService.Question question : questions) {
            List<String> options = new ArrayList<>(question.options());
            String correctAnswer = options.get(question.correctIndex());
            Collections.shuffle(options);
            randomized.add(new QuestionBankService.Question(question.topic(), question.level(), question.prompt(), options,
                    options.indexOf(correctAnswer)));
        }
        return new SessionExam(List.copyOf(randomized), System.currentTimeMillis());
    }

    public record SessionExam(List<QuestionBankService.Question> questions, long startedAt) {}

    public record ExamResult(int score, int total, int passingScore, boolean passed, int answered, boolean timeExpired) {}
}
