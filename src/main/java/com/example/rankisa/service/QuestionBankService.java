package com.example.rankisa.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.annotation.JsonCreator;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class QuestionBankService {
    private static final Map<Level, Integer> ASSOCIATE_LEVEL_COUNTS = Map.of(
            Level.EASY, 40,
            Level.INTERMEDIATE, 20);
    private static final Map<Level, Integer> PROFESSIONAL_LEVEL_COUNTS = Map.of(
            Level.EASY, 20,
            Level.INTERMEDIATE, 25,
            Level.ADVANCED, 15);
    private static final Map<Level, Integer> ARCHITECT_LEVEL_COUNTS = Map.of(
            Level.EASY, 10,
            Level.INTERMEDIATE, 20,
            Level.ADVANCED, 30);
    private static final Map<Level, Integer> SPECIALIST_LEVEL_COUNTS = Map.of(
            Level.EASY, 20,
            Level.INTERMEDIATE, 25,
            Level.ADVANCED, 15);
    private static final Map<Level, Integer> AGENTIC_SPECIALIST_LEVEL_COUNTS = Map.of(
            Level.EASY, 14,
            Level.INTERMEDIATE, 26,
            Level.ADVANCED, 20);
    private static final Map<Level, Integer> HR_PROFESSIONAL_LEVEL_COUNTS = Map.of(
            Level.EASY, 20,
            Level.INTERMEDIATE, 25,
            Level.ADVANCED, 15);
    private static final Map<Level, Integer> FINANCE_PROFESSIONAL_LEVEL_COUNTS = Map.of(
            Level.EASY, 20,
            Level.INTERMEDIATE, 25,
            Level.ADVANCED, 15);
    private static final Map<Level, Integer> MARKETING_PROFESSIONAL_LEVEL_COUNTS = Map.of(
            Level.EASY, 20,
            Level.INTERMEDIATE, 25,
            Level.ADVANCED, 15);

    private final Map<String, List<Question>> questionsByExam;

    public QuestionBankService(ObjectMapper objectMapper,
                               @Value("${rankisa.questions.caa-file:data/questions-caa.json}") String associateBankPath,
                               @Value("${rankisa.questions.cap-file:data/questions-cap.json}") String professionalBankPath,
                               @Value("${rankisa.questions.caia-file:data/questions-caia.json}") String architectBankPath,
                               @Value("${rankisa.questions.cgas-file:data/questions-cgas.json}") String generativeAiSpecialistBankPath,
                               @Value("${rankisa.questions.caais-file:data/questions-caais.json}") String agenticAiSpecialistBankPath,
                               @Value("${rankisa.questions.caap-file:data/questions-caap.json}") String accountingProfessionalBankPath,
                               @Value("${rankisa.questions.cahrp-file:data/questions-cahrp.json}") String hrProfessionalBankPath,
                               @Value("${rankisa.questions.caifp-file:data/questions-caifp.json}") String financeProfessionalBankPath,
                               @Value("${rankisa.questions.caimp-file:data/questions-caimp.json}") String marketingProfessionalBankPath,
                               @Value("${rankisa.questions.caibp-file:data/questions-caibp.json}") String bankingProfessionalBankPath,
                               @Value("${rankisa.questions.caba-file:data/questions-caba.json}") String businessAnalystBankPath,
                               @Value("${rankisa.questions.cad-file:data/questions-cad.json}") String softwareDeveloperBankPath,
                               @Value("${rankisa.questions.catap-file:data/questions-catap.json}") String talentAcquisitionBankPath,
                               @Value("${rankisa.questions.cahpp-file:data/questions-cahpp.json}") String healthcarePharmaBankPath) {
        Map<String, List<Question>> loaded = new HashMap<>();
        loaded.put("CAA", readBank(objectMapper, Path.of(associateBankPath), 60, ASSOCIATE_LEVEL_COUNTS));
        loaded.put("CAP", readBank(objectMapper, Path.of(professionalBankPath), 60, PROFESSIONAL_LEVEL_COUNTS));
        loaded.put("CAIA", readBank(objectMapper, Path.of(architectBankPath), 60, ARCHITECT_LEVEL_COUNTS));
        loaded.put("CGAS", readBank(objectMapper, Path.of(generativeAiSpecialistBankPath), 60, SPECIALIST_LEVEL_COUNTS));
        loaded.put("CAAIS", readBank(objectMapper, Path.of(agenticAiSpecialistBankPath), 60,
                AGENTIC_SPECIALIST_LEVEL_COUNTS));
        loaded.put("CAAP", readBank(objectMapper, Path.of(accountingProfessionalBankPath), 60, PROFESSIONAL_LEVEL_COUNTS));
        loaded.put("CAHRP", readBank(objectMapper, Path.of(hrProfessionalBankPath), 60, HR_PROFESSIONAL_LEVEL_COUNTS));
        loaded.put("CAIFP", readBank(objectMapper, Path.of(financeProfessionalBankPath), 60,
                FINANCE_PROFESSIONAL_LEVEL_COUNTS));
        loaded.put("CAIMP", readBank(objectMapper, Path.of(marketingProfessionalBankPath), 60,
                MARKETING_PROFESSIONAL_LEVEL_COUNTS));
        loaded.put("CAIBP", readBank(objectMapper, Path.of(bankingProfessionalBankPath), 60,
                PROFESSIONAL_LEVEL_COUNTS));
        loaded.put("CABA", readBank(objectMapper, Path.of(businessAnalystBankPath), 60,
                PROFESSIONAL_LEVEL_COUNTS));
        loaded.put("CAD", readBank(objectMapper, Path.of(softwareDeveloperBankPath), 60,
                PROFESSIONAL_LEVEL_COUNTS));
        loaded.put("CATAP", readBank(objectMapper, Path.of(talentAcquisitionBankPath), 60,
                PROFESSIONAL_LEVEL_COUNTS));
        loaded.put("CAHPP", readBank(objectMapper, Path.of(healthcarePharmaBankPath), 60,
                PROFESSIONAL_LEVEL_COUNTS));
        this.questionsByExam = Map.copyOf(loaded);
    }

    public List<Question> questions() {
        return questions("CAP");
    }

    public List<Question> questions(String examCode) {
        List<Question> questions = questionsByExam.get(examCode == null ? "" : examCode.trim().toUpperCase());
        if (questions == null) {
            throw new IllegalArgumentException("Unknown certification.");
        }
        return questions;
    }

    private List<Question> readBank(ObjectMapper objectMapper, Path path, int expectedSize,
                                    Map<Level, Integer> expectedLevelCounts) {
        if (!Files.isRegularFile(path)) {
            throw new IllegalStateException("Question bank file not found: " + path.toAbsolutePath());
        }
        try {
            List<BankQuestion> bankQuestions = objectMapper.readValue(path.toFile(), new TypeReference<>() {});
            return validateAndConvert(bankQuestions, path, expectedSize, expectedLevelCounts);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not read question bank file: " + path.toAbsolutePath(), exception);
        }
    }

    private List<Question> validateAndConvert(List<BankQuestion> bankQuestions, Path path, int expectedSize,
                                              Map<Level, Integer> expectedLevelCounts) {
        if (bankQuestions == null || bankQuestions.size() != expectedSize) {
            throw invalidBank(path, "Expected exactly " + expectedSize + " questions.");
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

        if (!levelCounts.equals(expectedLevelCounts)) {
            throw invalidBank(path, "Difficulty counts must be " + expectedLevelCounts + "; found " + levelCounts + ".");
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
        ADVANCED;

        @JsonCreator
        public static Level fromJson(String value) {
            return value == null ? null : valueOf(value.trim().toUpperCase(Locale.ROOT));
        }
    }
}
