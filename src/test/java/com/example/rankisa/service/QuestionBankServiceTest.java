package com.example.rankisa.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import com.example.rankisa.catalog.CertificationCatalog;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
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
                "data/questions-caimp.json",
                "data/questions-caibp.json",
                "data/questions-caba.json",
                "data/questions-cad.json",
                "data/questions-catap.json",
                "data/questions-cahpp.json");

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

        var bankingQuestions = questionBankService.questions("CAIBP");
        Assertions.assertEquals(60, bankingQuestions.size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 20L,
                QuestionBankService.Level.INTERMEDIATE, 25L,
                QuestionBankService.Level.ADVANCED, 15L), bankingQuestions.stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));

        var developerQuestions = questionBankService.questions("CAD");
        Assertions.assertEquals(60, developerQuestions.size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 20L,
                QuestionBankService.Level.INTERMEDIATE, 25L,
                QuestionBankService.Level.ADVANCED, 15L), developerQuestions.stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));

        var analystQuestions = questionBankService.questions("CABA");
        Assertions.assertEquals(60, analystQuestions.size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 20L,
                QuestionBankService.Level.INTERMEDIATE, 25L,
                QuestionBankService.Level.ADVANCED, 15L), analystQuestions.stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));

        var talentQuestions = questionBankService.questions("CATAP");
        Assertions.assertEquals(60, talentQuestions.size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 20L,
                QuestionBankService.Level.INTERMEDIATE, 25L,
                QuestionBankService.Level.ADVANCED, 15L), talentQuestions.stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));

        var healthcareQuestions = questionBankService.questions("CAHPP");
        Assertions.assertEquals(60, healthcareQuestions.size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 20L,
                QuestionBankService.Level.INTERMEDIATE, 25L,
                QuestionBankService.Level.ADVANCED, 15L), healthcareQuestions.stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));

        var catalog = new CertificationCatalog(999, 1999, 1999, 1999, 1999,
                1999, 1999, 1999, 1999, 1999, 1999, 1999, 1999, 1999);
        Assertions.assertEquals("Certified AI Banking Professional (CAIBP)", catalog.require("CAIBP").title());
        Assertions.assertEquals("Certified AI Business Analyst (CABA)", catalog.require("CABA").title());
        Assertions.assertEquals(1999, catalog.require("CABA").feeRupees());
        Assertions.assertEquals(100, catalog.require("CABA").detail().blueprint().stream()
                .mapToInt(CertificationCatalog.BlueprintItem::percent).sum());
        Assertions.assertEquals("Certified AI Talent Acquisition Professional (CATAP)", catalog.require("CATAP").title());
        Assertions.assertEquals(1999, catalog.require("CATAP").feeRupees());
        Assertions.assertEquals(100, catalog.require("CATAP").detail().blueprint().stream()
                .mapToInt(CertificationCatalog.BlueprintItem::percent).sum());
        Assertions.assertEquals("Certified AI Software Developer (CAD)", catalog.require("CAD").title());
        Assertions.assertEquals(1999, catalog.require("CAD").feeRupees());
        Assertions.assertTrue(Files.isRegularFile(Path.of("data", "guide", "caibp-study-guide.pdf")));
        Assertions.assertTrue(Files.isRegularFile(Path.of("data", "guide", "caba-study-guide.pdf")));
        Assertions.assertTrue(Files.isRegularFile(Path.of("data", "guide", "cad-study-guide.pdf")));
        Assertions.assertTrue(Files.isRegularFile(Path.of("data", "guide", "catap-study-guide.pdf")));
        Assertions.assertEquals("Certified AI Healthcare & Pharma Professional (CAHPP)", catalog.require("CAHPP").title());
        Assertions.assertEquals(1999, catalog.require("CAHPP").feeRupees());
        Assertions.assertTrue(Files.isRegularFile(Path.of("data", "guide", "cahpp-study-guide.pdf")));
    }
}
