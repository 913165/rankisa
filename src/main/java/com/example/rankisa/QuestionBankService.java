package com.example.rankisa;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class QuestionBankService {
    private static final Map<Level, Integer> EXPECTED_LEVEL_COUNTS = Map.of(
            Level.EASY, 20,
            Level.INTERMEDIATE, 25,
            Level.ADVANCED, 15);

    private final List<Question> questions;

    public QuestionBankService(ObjectMapper objectMapper,
                               @Value("${rankisa.questions.file:data/questions-bank.json}") String questionBankPath) {
        Path path = Path.of(questionBankPath);
        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException("Question bank file not found: " + path.toAbsolutePath());
        }

        try {
            List<BankQuestion> bankQuestions = objectMapper.readValue(path.toFile(), new TypeReference<>() {});
            this.questions = validateAndConvert(bankQuestions, path);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not read question bank file: " + path.toAbsolutePath(), exception);
        }
    }

    public List<Question> questions() {
        return questions;
    }

    private List<Question> validateAndConvert(List<BankQuestion> bankQuestions, Path path) {
        if (bankQuestions == null || bankQuestions.size() != 60) {
            throw invalidBank(path, "Expected exactly 60 questions.");
        }

        List<Question> validated = new ArrayList<>(bankQuestions.size());
        Set<String> ids = new HashSet<>();
        Map<Level, Integer> levelCounts = new EnumMap<>(Level.class);
        for (BankQuestion bankQuestion : bankQuestions) {
            if (bankQuestion == null || isBlank(bankQuestion.id()) || !ids.add(bankQuestion.id())) {
                throw invalidBank(path, "Every question must have a unique, non-empty id.");
            }
            if (isBlank(bankQuestion.topic()) || bankQuestion.level() == null || isBlank(bankQuestion.prompt())) {
                throw invalidBank(path, "Question " + bankQuestion.id() + " must have a topic, level, and prompt.");
            }
            if (bankQuestion.options() == null || bankQuestion.options().size() != 4
                    || bankQuestion.options().stream().anyMatch(QuestionBankService::isBlank)) {
                throw invalidBank(path, "Question " + bankQuestion.id() + " must have exactly four non-empty options.");
            }

            int correctIndex = bankQuestion.options().indexOf(bankQuestion.correctAnswer());
            if (isBlank(bankQuestion.correctAnswer()) || correctIndex < 0
                    || bankQuestion.options().lastIndexOf(bankQuestion.correctAnswer()) != correctIndex) {
                throw invalidBank(path, "Question " + bankQuestion.id() + " must identify exactly one option as correctAnswer.");
            }

            levelCounts.merge(bankQuestion.level(), 1, Integer::sum);
            validated.add(new Question(bankQuestion.topic(), bankQuestion.level(), bankQuestion.prompt(),
                    List.copyOf(bankQuestion.options()), correctIndex));
        }

        if (!levelCounts.equals(EXPECTED_LEVEL_COUNTS)) {
            throw invalidBank(path, "Difficulty counts must be 20 EASY, 25 INTERMEDIATE, and 15 ADVANCED; found "
                    + levelCounts + ".");
        }
        return List.copyOf(validated);
    }

    private IllegalStateException invalidBank(Path path, String reason) {
        return new IllegalStateException("Invalid question bank " + path.toAbsolutePath() + ": " + reason);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record BankQuestion(String id, String topic, Level level, String prompt,
                                List<String> options, String correctAnswer) {}

    public record Question(String topic, Level level, String prompt, List<String> options, int correctIndex) {}

    public enum Level {
        EASY,
        INTERMEDIATE,
        ADVANCED
    }
}
