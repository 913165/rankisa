package com.example.rankisa.controller;

import com.example.rankisa.catalog.CertificationCatalog;
import com.example.rankisa.service.CertificateTemplateService;
import com.example.rankisa.service.ExamAccessService;
import com.example.rankisa.service.ExamAttemptService;
import com.example.rankisa.service.QuestionBankService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.ui.ExtendedModelMap;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExamPracticeTest {
    private final QuestionBankService questionBankService = mock(QuestionBankService.class);
    private final ExamAccessService examAccessService = mock(ExamAccessService.class);
    private final ExamAttemptService examAttemptService = mock(ExamAttemptService.class);
    private final CertificationCatalog catalog = new CertificationCatalog(
            999, 1999, 1999, 1999, 1999, 1999, 1999, 1999, 1999, 1999, 1999, 1999, 1999, 1999);
    private final ExamController examController = new ExamController(
            questionBankService, examAccessService, examAttemptService, catalog,
            mock(CertificateTemplateService.class), mock(com.example.rankisa.service.CredentialService.class));
    private final UsernamePasswordAuthenticationToken learner = new UsernamePasswordAuthenticationToken(
            "learner@example.com", "n/a", AuthorityUtils.createAuthorityList("ROLE_USER"));

    @BeforeEach
    void provideQuestionBank() {
        when(questionBankService.questions(anyString())).thenReturn(
                java.util.stream.IntStream.range(0, 60)
                        .mapToObj(index -> new QuestionBankService.Question(
                                "Basics", QuestionBankService.Level.EASY, "Question " + index,
                                List.of("A", "B", "C", "D"), 0))
                        .toList());
    }

    @Test
    void everyCertificationHasPracticeWithoutAccessOrAttemptChanges() {
        MockHttpSession session = new MockHttpSession();

        for (CertificationCatalog.Certification certification : catalog.all()) {
            String code = certification.code();
            assertEquals("redirect:/practice/" + code, examController.startPractice(code, session));

            ExtendedModelMap examModel = new ExtendedModelMap();
            assertEquals("exam", examController.practiceExam(code, session, examModel, learner));
            assertEquals(Boolean.TRUE, examModel.getAttribute("isPractice"));
            assertEquals("/practice/" + code + "/submit", examModel.getAttribute("submitAction"));
            List<?> practiceQuestions = (List<?>) examModel.getAttribute("questions");
            assertNotNull(practiceQuestions);
            assertEquals(15, practiceQuestions.size());

            ExtendedModelMap resultModel = new ExtendedModelMap();
            assertEquals("result", examController.submitPractice(
                    code, Map.of(), session, learner, resultModel));
            assertEquals(Boolean.TRUE, resultModel.getAttribute("isPractice"));
            ExamController.ExamResult result = (ExamController.ExamResult) resultModel.getAttribute("result");
            assertNotNull(result);
            assertEquals(15, result.total());
            assertFalse(result.passed());

            assertEquals("redirect:/dashboard",
                    examController.exam(code, session, new ExtendedModelMap(), learner));
        }

        verify(examAccessService, never()).hasAccess(anyString(), anyString());
        verify(examAttemptService, never()).status(anyString(), anyString());
        verify(examAttemptService, never()).completeAttempt(anyString(), anyString(), org.mockito.ArgumentMatchers.anyBoolean());
    }
}
