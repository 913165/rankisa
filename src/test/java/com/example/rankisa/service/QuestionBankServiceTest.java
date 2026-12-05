package com.example.rankisa.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.stream.Collectors;

class QuestionBankServiceTest {
    @Test
    void loadsCahrpQuestionsWithExpectedDifficultyDistribution() {
        QuestionBankService questionBankService = new QuestionBankService(
                new ObjectMapper(),
                "data/questions-caa.json",
                "data/questions-cap.json",
                "data/questions-caia.json",
                "data/questions-cgas.json",
                "data/questions-caais.json",
                "data/questions-caap.json",
                "data/questions-cahrp.json",
                "data/questions-caifp.json",
                "data/questions-caimp.json");

        var questions = questionBankService.questions("CAHRP");
        Assertions.assertEquals(60, questions.size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 20L,
                QuestionBankService.Level.INTERMEDIATE, 25L,
                QuestionBankService.Level.ADVANCED, 15L), questions.stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));

        var financeQuestions = questionBankService.questions("CAIFP");
        Assertions.assertEquals(60, financeQuestions.size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 20L,
                QuestionBankService.Level.INTERMEDIATE, 25L,
                QuestionBankService.Level.ADVANCED, 15L), financeQuestions.stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));

        var marketingQuestions = questionBankService.questions("CAIMP");
        Assertions.assertEquals(60, marketingQuestions.size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 20L,
                QuestionBankService.Level.INTERMEDIATE, 25L,
                QuestionBankService.Level.ADVANCED, 15L), marketingQuestions.stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));
    }
}
