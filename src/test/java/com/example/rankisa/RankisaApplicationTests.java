package com.example.rankisa;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.UserDetailsManager;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;
import java.util.stream.Collectors;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:rankisa-test;DB_CLOSE_DELAY=-1",
        "rankisa.admin.email=admin@rankisa.in",
        "rankisa.admin.password=sam123#",
        "rankisa.test-user.email=datatest@rankisa.in",
        "rankisa.test-user.password=datatest123#",
        "rankisa.test-user.previous-email=datatest@example.com"
})
class RankisaApplicationTests {

    @Autowired
    private UserDetailsManager userDetailsManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    @Qualifier("provisionInitialAdmin")
    private CommandLineRunner provisionInitialAdmin;

    @Autowired
    @Qualifier("provisionTestLearner")
    private CommandLineRunner provisionTestLearner;

    @Autowired
    private QuestionBankService questionBankService;

    @Autowired
    private ExamSimulationService simulationService;

    @Test
    void loadsAllQuestionsAndExpectedDifficultyDistributionFromJson() {
        var questions = questionBankService.questions();

        Assertions.assertEquals(60, questions.size());
        Assertions.assertEquals(Map.of(
                QuestionBankService.Level.EASY, 20L,
                QuestionBankService.Level.INTERMEDIATE, 25L,
                QuestionBankService.Level.ADVANCED, 15L), questions.stream()
                .collect(Collectors.groupingBy(QuestionBankService.Question::level, Collectors.counting())));
        Assertions.assertTrue(questions.stream().allMatch(question ->
                question.options().size() == 4
                        && question.correctIndex() >= 0
                        && question.correctIndex() < question.options().size()));
    }

    @Test
    void configuredAdminPasswordIsSynchronizedWhenItChanges() throws Exception {
        UserDetails admin = userDetailsManager.loadUserByUsername("admin@rankisa.in");
        userDetailsManager.updateUser(User.withUserDetails(admin)
                .password(passwordEncoder.encode("stale-test-password"))
                .build());

        provisionInitialAdmin.run(new String[0]);

        UserDetails synchronizedAdmin = userDetailsManager.loadUserByUsername("admin@rankisa.in");
        Assertions.assertTrue(passwordEncoder.matches("sam123#", synchronizedAdmin.getPassword()));
        Assertions.assertTrue(synchronizedAdmin.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())));
    }

    @Test
    void provisionsConfiguredTestLearnerWithoutChangingItsRole() throws Exception {
        UserDetails learner = userDetailsManager.loadUserByUsername("datatest@rankisa.in");
        userDetailsManager.updateUser(User.withUserDetails(learner)
                .password(passwordEncoder.encode("stale-test-password"))
                .build());

        provisionTestLearner.run(new String[0]);

        UserDetails synchronizedLearner = userDetailsManager.loadUserByUsername("datatest@rankisa.in");
        Assertions.assertTrue(passwordEncoder.matches("datatest123#", synchronizedLearner.getPassword()));
        Assertions.assertTrue(synchronizedLearner.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_USER".equals(authority.getAuthority())));
        Assertions.assertFalse(synchronizedLearner.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())));
        Assertions.assertEquals("INTERNAL", jdbcTemplate.queryForObject(
                "SELECT account_type FROM users WHERE username = ?", String.class, "datatest@rankisa.in"));
    }

    @Test
    void migratesTheConfiguredTestLearnerFromItsPreviousEmail() throws Exception {
        userDetailsManager.deleteUser("datatest@rankisa.in");
        userDetailsManager.createUser(User.withUsername("datatest@example.com")
                .password(passwordEncoder.encode("old-test-password"))
                .authorities("ROLE_USER")
                .build());

        provisionTestLearner.run(new String[0]);

        Assertions.assertFalse(userDetailsManager.userExists("datatest@example.com"));
        Assertions.assertTrue(userDetailsManager.userExists("datatest@rankisa.in"));
        Assertions.assertEquals("INTERNAL", jdbcTemplate.queryForObject(
                "SELECT account_type FROM users WHERE username = ?", String.class, "datatest@rankisa.in"));
    }

    @Test
    void generatesSimulationOnlyForInternalLearnersWithConfiguredScore() {
        long simulationId = simulationService.generate("datatest@rankisa.in", 80);

        var simulation = simulationService.findForLearner(simulationId, "datatest@rankisa.in").orElseThrow();
        Assertions.assertEquals(80, simulation.simulationPercent());
        Assertions.assertEquals("READY", simulation.status());
        var snapshot = simulationService.snapshot(simulation);
        long correctAnswers = java.util.stream.IntStream.range(0, snapshot.questions().size())
                .filter(index -> snapshot.answers().get(index) == snapshot.questions().get(index).correctIndex())
                .count();
        Assertions.assertEquals(48, correctAnswers);
        Assertions.assertTrue(snapshot.answers().stream().allMatch(answer -> answer != null));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> simulationService.generate("datatest@rankisa.in", 75));
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> simulationService.generate("datatest@example.com", 70));

        var activeSimulation = simulationService.startOrResume(simulationId, "datatest@rankisa.in");
        var submittedAnswers = new java.util.ArrayList<>(snapshot.answers());
        submittedAnswers.set(0, snapshot.questions().get(0).correctIndex());
        var result = new ExamController.ExamResult(42, 60, 42, true, 60, false);
        simulationService.complete(activeSimulation, result,
                new ExamSimulationService.Snapshot(snapshot.questions(), activeSimulation.startedAt(), submittedAnswers));

        var completedSimulation = simulationService.findById(simulationId).orElseThrow();
        Assertions.assertEquals("COMPLETED", completedSimulation.status());
        Assertions.assertEquals(snapshot.questions().get(0).correctIndex(),
                simulationService.snapshot(completedSimulation).answers().get(0));
    }

}
