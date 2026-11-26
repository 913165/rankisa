package com.example.rankisa;

import com.example.rankisa.ExamController.ExamResult;
import com.example.rankisa.QuestionBankService.Question;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class ExamSimulationService {
    private static final long DURATION_MILLIS = 90 * 60 * 1000L;

    private final JdbcTemplate jdbcTemplate;
    private final QuestionBankService questionBankService;
    private final ObjectMapper objectMapper;

    public ExamSimulationService(JdbcTemplate jdbcTemplate, QuestionBankService questionBankService,
                                 ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.questionBankService = questionBankService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public long generate(String learnerEmail, int simulationPercent) {
        String email = normalizeEmail(learnerEmail);
        if (simulationPercent < 10 || simulationPercent > 90 || simulationPercent % 10 != 0) {
            throw new IllegalArgumentException("Simulation percentage must be from 10% to 90% in increments of 10%.");
        }
        Integer eligible = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users u JOIN authorities a ON a.username = u.username "
                        + "WHERE u.username = ? AND u.account_type = 'INTERNAL' AND a.authority = 'ROLE_USER'",
                Integer.class, email);
        if (eligible == null || eligible != 1) {
            throw new IllegalArgumentException("Simulations can only be generated for internal learner accounts.");
        }
        Snapshot snapshot = createPrefilledSnapshot(simulationPercent);
        long now = System.currentTimeMillis();
        jdbcTemplate.update("DELETE FROM exam_simulations WHERE username = ?", email);
        jdbcTemplate.update("INSERT INTO exam_simulations (username, simulation_percent, status, "
                        + "question_snapshot, created_at) VALUES (?, ?, 'READY', ?, ?)",
                email, simulationPercent, writeSnapshot(snapshot), now);
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM exam_simulations WHERE username = ?", Long.class, email);
    }

    public Optional<ExamSimulation> latestForLearner(String learnerEmail) {
        List<ExamSimulation> simulations = jdbcTemplate.query(
                "SELECT id, username, simulation_percent, status, question_snapshot, started_at, score, answered "
                        + "FROM exam_simulations WHERE username = ? ORDER BY created_at DESC, id DESC FETCH FIRST 1 ROW ONLY",
                (rs, row) -> new ExamSimulation(rs.getLong("id"), rs.getString("username"),
                        rs.getInt("simulation_percent"), rs.getString("status"), rs.getString("question_snapshot"),
                        rs.getObject("started_at", Long.class), rs.getObject("score", Integer.class),
                        rs.getObject("answered", Integer.class)), normalizeEmail(learnerEmail));
        return simulations.stream().findFirst();
    }

    public Optional<ExamSimulation> findForLearner(long id, String learnerEmail) {
        List<ExamSimulation> simulations = jdbcTemplate.query(
                "SELECT id, username, simulation_percent, status, question_snapshot, started_at, score, answered "
                        + "FROM exam_simulations WHERE id = ? AND username = ?",
                (rs, row) -> new ExamSimulation(rs.getLong("id"), rs.getString("username"),
                        rs.getInt("simulation_percent"), rs.getString("status"), rs.getString("question_snapshot"),
                        rs.getObject("started_at", Long.class), rs.getObject("score", Integer.class),
                        rs.getObject("answered", Integer.class)), id, normalizeEmail(learnerEmail));
        return simulations.stream().findFirst();
    }

    public Optional<ExamSimulation> findById(long id) {
        List<ExamSimulation> simulations = jdbcTemplate.query(
                "SELECT id, username, simulation_percent, status, question_snapshot, started_at, score, answered "
                        + "FROM exam_simulations WHERE id = ?",
                (rs, row) -> new ExamSimulation(rs.getLong("id"), rs.getString("username"),
                        rs.getInt("simulation_percent"), rs.getString("status"), rs.getString("question_snapshot"),
                        rs.getObject("started_at", Long.class), rs.getObject("score", Integer.class),
                        rs.getObject("answered", Integer.class)), id);
        return simulations.stream().findFirst();
    }

    @Transactional
    public ExamSimulation startOrResume(long id, String learnerEmail) {
        ExamSimulation simulation = findForLearner(id, learnerEmail)
                .orElseThrow(() -> new IllegalArgumentException("Exam simulation not found for this learner."));
        if ("COMPLETED".equals(simulation.status())) {
            return simulation;
        }
        if ("READY".equals(simulation.status())) {
            Snapshot savedSnapshot = snapshot(simulation);
            Snapshot activeSnapshot = new Snapshot(savedSnapshot.questions(), System.currentTimeMillis(),
                    savedSnapshot.answers());
            jdbcTemplate.update("UPDATE exam_simulations SET status = 'IN_PROGRESS', question_snapshot = ?, started_at = ? "
                            + "WHERE id = ? AND username = ? AND status = 'READY'",
                    writeSnapshot(activeSnapshot), activeSnapshot.startedAt(), id, normalizeEmail(learnerEmail));
            simulation = findForLearner(id, learnerEmail)
                    .orElseThrow(() -> new IllegalArgumentException("Exam simulation not found for this learner."));
        }
        return simulation;
    }

    public Snapshot snapshot(ExamSimulation simulation) {
        if (!("READY".equals(simulation.status()) || "IN_PROGRESS".equals(simulation.status())
                || "COMPLETED".equals(simulation.status())) || simulation.questionSnapshot() == null) {
            throw new IllegalStateException("This exam simulation has no question set.");
        }
        try {
            Snapshot snapshot = objectMapper.readValue(simulation.questionSnapshot(), new TypeReference<>() {});
            if (snapshot == null || snapshot.questions() == null || snapshot.answers() == null) {
                throw new IllegalStateException("The saved simulation question set is incomplete.");
            }
            return snapshot;
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not load the saved simulation question set.", exception);
        }
    }

    @Transactional
    public void complete(ExamSimulation simulation, ExamResult result, Snapshot submittedSnapshot) {
        int updated = jdbcTemplate.update("UPDATE exam_simulations SET status = 'COMPLETED', score = ?, answered = ?, "
                        + "question_snapshot = ?, completed_at = ? "
                        + "WHERE id = ? AND username = ? AND status = 'IN_PROGRESS'",
                result.score(), result.answered(), writeSnapshot(submittedSnapshot), System.currentTimeMillis(),
                simulation.id(), simulation.username());
        if (updated != 1) {
            throw new IllegalStateException("The exam simulation was already submitted or is no longer active.");
        }
    }

    public ExamResult result(ExamSimulation simulation) {
        if (!"COMPLETED".equals(simulation.status()) || simulation.score() == null || simulation.answered() == null) {
            throw new IllegalStateException("This exam simulation has not been submitted.");
        }
        int total = questionBankService.questions().size();
        int passingScore = (int) Math.ceil(total * 0.70);
        return new ExamResult(simulation.score(), total, passingScore, simulation.score() >= passingScore,
                simulation.answered(), simulation.startedAt() != null
                && System.currentTimeMillis() - simulation.startedAt() >= DURATION_MILLIS);
    }

    private List<Question> createRandomizedQuestions() {
        List<Question> questions = new ArrayList<>(questionBankService.questions());
        Collections.shuffle(questions);
        List<Question> randomized = new ArrayList<>(questions.size());
        for (Question question : questions) {
            List<String> options = new ArrayList<>(question.options());
            String correctAnswer = options.get(question.correctIndex());
            Collections.shuffle(options);
            randomized.add(new Question(question.topic(), question.level(), question.prompt(), options,
                    options.indexOf(correctAnswer)));
        }
        return List.copyOf(randomized);
    }

    private Snapshot createPrefilledSnapshot(int simulationPercent) {
        List<Question> questions = createRandomizedQuestions();
        int correctCount = questions.size() * simulationPercent / 100;
        List<Integer> questionOrder = new ArrayList<>();
        for (int i = 0; i < questions.size(); i++) {
            questionOrder.add(i);
        }
        Collections.shuffle(questionOrder);
        List<Integer> answers = new ArrayList<>(Collections.nCopies(questions.size(), null));
        for (int i = 0; i < questionOrder.size(); i++) {
            int questionIndex = questionOrder.get(i);
            Question question = questions.get(questionIndex);
            int selectedAnswer = question.correctIndex();
            if (i >= correctCount) {
                do {
                    selectedAnswer = java.util.concurrent.ThreadLocalRandom.current()
                            .nextInt(question.options().size());
                } while (selectedAnswer == question.correctIndex());
            }
            answers.set(questionIndex, selectedAnswer);
        }
        return new Snapshot(questions, null, List.copyOf(answers));
    }

    private String writeSnapshot(Snapshot snapshot) {
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not save the exam simulation question set.", exception);
        }
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public record ExamSimulation(long id, String username, int simulationPercent, String status, String questionSnapshot,
                                 Long startedAt, Integer score, Integer answered) {}

    public record Snapshot(List<Question> questions, Long startedAt, List<Integer> answers) {}
}
