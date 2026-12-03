package com.quizplatform;

import com.quizplatform.dao.AttemptDAO;
import com.quizplatform.dao.QuizDAO;
import com.quizplatform.dao.SystemSettingsDAO;
import com.quizplatform.dao.impl.AttemptDAOImpl;
import com.quizplatform.dao.impl.QuizDAOImpl;
import com.quizplatform.database.DatabaseConnection;
import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.exception.TimeExpiredException;
import com.quizplatform.gui.CreateQuizPanel;
import com.quizplatform.gui.QuizAttemptPanel;
import com.quizplatform.model.Answer;
import com.quizplatform.model.AttemptStatus;
import com.quizplatform.model.Option;
import com.quizplatform.model.Participant;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizAttempt;
import com.quizplatform.model.QuizCreator;
import com.quizplatform.model.QuizStatus;
import com.quizplatform.model.Result;
import com.quizplatform.model.Role;
import com.quizplatform.service.QuizService;
import com.quizplatform.service.ResultService;
import com.quizplatform.service.ScoreService;
import com.quizplatform.service.SystemSettingsService;
import com.quizplatform.service.UserService;
import com.quizplatform.servlet.WebPages;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JTextField;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Integration and unit tests covering Phase 3 critical functionality:
 *  1. Creator ownership & role authorization enforcement
 *  2. Quiz status transition validation
 *  3. Global system settings integration (pass_percentage, timer_enabled, default_duration_minutes, platform_name)
 */
class Phase3SecurityAndSettingsTest {

    private static final String H2_URL =
            "jdbc:h2:mem:phase3db;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1";

    private static QuizCreator creatorA;
    private static QuizCreator creatorB;
    private static Participant participant;

    @BeforeAll
    static void initDatabase() throws Exception {
        DatabaseConnection.configure(H2_URL, "sa", "");
        SystemSettingsService.invalidateCache();

        String rawSchema = Files.readString(Path.of("database", "schema.sql"));
        StringBuilder cleaned = new StringBuilder();
        for (String line : rawSchema.split("\n")) {
            int comment = line.indexOf("--");
            cleaned.append(comment >= 0 ? line.substring(0, comment) : line).append('\n');
        }
        String sql = cleaned.toString().replaceAll("(?i)ENGINE\\s*=[^;]*", "");
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement()) {
            for (String part : sql.split(";")) {
                String s = part.trim();
                if (s.isEmpty()) continue;
                String upper = s.toUpperCase();
                if (upper.startsWith("CREATE DATABASE") || upper.startsWith("USE ")) continue;
                st.execute(s);
            }
            st.execute("INSERT INTO roles (role_id, role_name) VALUES (1, 'ADMIN'), (2, 'QUIZ_CREATOR'), (3, 'PARTICIPANT')");
        }

        UserService userService = new UserService();
        creatorA = (QuizCreator) userService.createUser(
                new QuizCreator(0, "Creator Alpha", "alpha@phase3.test", "secret123"));
        creatorB = (QuizCreator) userService.createUser(
                new QuizCreator(0, "Creator Beta", "beta@phase3.test", "secret123"));
        participant = (Participant) userService.createUser(
                new Participant(0, "Student Gamma", "gamma@phase3.test", "secret123"));
    }

    @BeforeEach
    void resetSettingsToDefaults() throws Exception {
        DatabaseConnection.configure(H2_URL, "sa", "");
        SystemSettingsService settings = new SystemSettingsService();
        settings.updateSetting(SystemSettingsService.KEY_DEFAULT_DURATION, "10");
        settings.updateSetting(SystemSettingsService.KEY_TIMER_ENABLED, "true");
        settings.updateSetting(SystemSettingsService.KEY_PASS_PERCENTAGE, "60");
        settings.updateSetting(SystemSettingsService.KEY_PLATFORM_NAME, SystemSettingsService.DEFAULT_PLATFORM_NAME);
        SystemSettingsService.invalidateCache();
    }

    private Quiz createOwnedQuizWithOneQuestion(QuizService quizService, QuizCreator owner, String title)
            throws Exception {
        Quiz quiz = new Quiz(title, "Test quiz description", 10);
        // Even if UI sets wrong createdBy, authenticated creator ID must win
        quiz.setCreatedBy(creatorB.getId());
        quizService.createQuiz(quiz, owner.getId(), owner.getRole());
        assertEquals(owner.getId(), quiz.getCreatedBy());

        Question q = new Question("Sample question for " + title + "?", 2, "Sample explanation");
        q.setQuizId(quiz.getId());
        q.addOption(new Option("Correct Answer", 1, true));
        q.addOption(new Option("Wrong Answer", 2, false));
        quizService.addQuestion(q, owner.getId(), owner.getRole());
        return quiz;
    }

    @Test
    @DisplayName("Creator ownership: blocks cross-creator update, delete, submit, and question authoring")
    void enforcesCreatorOwnershipAcrossQuizAndQuestionOperations() throws Exception {
        QuizService quizService = new QuizService();
        Quiz ownedByA = createOwnedQuizWithOneQuestion(quizService, creatorA, "Owned By Alpha");
        Quiz ownedByB = createOwnedQuizWithOneQuestion(quizService, creatorB, "Owned By Beta");
        int questionOfA = quizService.getQuestionsForAuthoring(ownedByA.getId(), creatorA.getId(), Role.QUIZ_CREATOR)
                .get(0).getId();

        // Creator B cannot update Alpha's quiz metadata
        Quiz tamperedUpdate = new Quiz("Hijacked Title", "Hijacked description", 25);
        tamperedUpdate.setId(ownedByA.getId());
        tamperedUpdate.setCreatedBy(creatorA.getId()); // spoofed body field
        assertThrows(InvalidQuizException.class,
                () -> quizService.updateQuiz(tamperedUpdate, creatorB.getId(), Role.QUIZ_CREATOR));
        assertEquals("Owned By Alpha", quizService.getQuizById(ownedByA.getId()).getTitle());

        // Participant cannot update or delete even if creator ID were passed
        assertThrows(InvalidQuizException.class,
                () -> quizService.updateQuiz(tamperedUpdate, creatorA.getId(), Role.PARTICIPANT));

        // Creator B cannot add, view, update, or delete questions in Alpha's quiz
        Question injectedQ = new Question("Injected Question?", 1, "");
        injectedQ.setQuizId(ownedByA.getId());
        injectedQ.addOption(new Option("Yes", 1, true));
        injectedQ.addOption(new Option("No", 2, false));
        assertThrows(InvalidQuizException.class,
                () -> quizService.addQuestion(injectedQ, creatorB.getId(), Role.QUIZ_CREATOR));
        assertThrows(InvalidQuizException.class,
                () -> quizService.getQuestionsForAuthoring(ownedByA.getId(), creatorB.getId(), Role.QUIZ_CREATOR));

        // Cross-quiz IDOR: Creator B sends Beta's quizId with Alpha's questionId
        Question crossQuizUpdate = new Question("Tampered Q", 5, "");
        crossQuizUpdate.setId(questionOfA);
        crossQuizUpdate.setQuizId(ownedByB.getId());
        crossQuizUpdate.addOption(new Option("A", 1, true));
        crossQuizUpdate.addOption(new Option("B", 2, false));
        assertThrows(InvalidQuizException.class,
                () -> quizService.updateQuestion(crossQuizUpdate, creatorB.getId(), Role.QUIZ_CREATOR));
        assertThrows(InvalidQuizException.class,
                () -> quizService.deleteQuestion(questionOfA, ownedByB.getId(), creatorB.getId(), Role.QUIZ_CREATOR));
        assertThrows(InvalidQuizException.class,
                () -> quizService.deleteQuestion(questionOfA, ownedByA.getId(), creatorB.getId(), Role.QUIZ_CREATOR));

        // Creator B cannot submit or delete Alpha's quiz
        assertThrows(InvalidQuizException.class,
                () -> quizService.submitForApproval(ownedByA.getId(), creatorB.getId(), Role.QUIZ_CREATOR));
        assertThrows(InvalidQuizException.class,
                () -> quizService.deleteQuiz(ownedByA.getId(), creatorB.getId(), Role.QUIZ_CREATOR));

        // Authorized owner operations succeed
        Quiz validUpdate = new Quiz("Alpha Updated Quiz", "Updated valid description", 15);
        validUpdate.setId(ownedByA.getId());
        quizService.updateQuiz(validUpdate, creatorA.getId(), Role.QUIZ_CREATOR);
        assertEquals("Alpha Updated Quiz", quizService.getQuizById(ownedByA.getId()).getTitle());
        assertEquals(15, quizService.getQuizById(ownedByA.getId()).getDurationMinutes());

        // Non-admin cannot approve or reject quizzes
        assertThrows(InvalidQuizException.class,
                () -> quizService.approveQuiz(ownedByA.getId(), Role.QUIZ_CREATOR));
        assertThrows(InvalidQuizException.class,
                () -> quizService.rejectQuiz(ownedByA.getId(), Role.PARTICIPANT));

        // Clean up authorized owner delete
        quizService.deleteQuiz(ownedByB.getId(), creatorB.getId(), Role.QUIZ_CREATOR);
        assertEquals(null, quizService.getQuizById(ownedByB.getId()));
    }

    @Test
    @DisplayName("Quiz status transitions: DRAFT/REJECTED -> PENDING_APPROVAL allowed; PENDING_APPROVAL/APPROVED/PUBLISHED blocked")
    void enforcesValidStatusTransitions() throws Exception {
        QuizService quizService = new QuizService();
        QuizDAO quizDAO = new QuizDAOImpl();
        Quiz quiz = createOwnedQuizWithOneQuestion(quizService, creatorA, "Status Lifecycle Quiz");
        assertEquals(QuizStatus.DRAFT, quiz.getStatus());

        // DRAFT -> PENDING_APPROVAL allowed
        quizService.submitForApproval(quiz.getId(), creatorA.getId(), Role.QUIZ_CREATOR);
        assertEquals(QuizStatus.PENDING_APPROVAL, quizService.getQuizById(quiz.getId()).getStatus());

        // PENDING_APPROVAL -> submitForApproval blocked
        assertThrows(InvalidQuizException.class,
                () -> quizService.submitForApproval(quiz.getId(), creatorA.getId(), Role.QUIZ_CREATOR));

        // Admin approves -> APPROVED
        quizService.approveQuiz(quiz.getId(), Role.ADMIN);
        assertEquals(QuizStatus.APPROVED, quizService.getQuizById(quiz.getId()).getStatus());

        // APPROVED -> submitForApproval blocked
        assertThrows(InvalidQuizException.class,
                () -> quizService.submitForApproval(quiz.getId(), creatorA.getId(), Role.QUIZ_CREATOR));

        // Admin rejects -> REJECTED
        quizService.rejectQuiz(quiz.getId(), Role.ADMIN);
        assertEquals(QuizStatus.REJECTED, quizService.getQuizById(quiz.getId()).getStatus());

        // REJECTED -> PENDING_APPROVAL allowed
        quizService.submitForApproval(quiz.getId(), creatorA.getId(), Role.QUIZ_CREATOR);
        assertEquals(QuizStatus.PENDING_APPROVAL, quizService.getQuizById(quiz.getId()).getStatus());

        // PUBLISHED -> submitForApproval blocked
        quizDAO.updateQuizStatus(quiz.getId(), QuizStatus.PUBLISHED.name());
        assertThrows(InvalidQuizException.class,
                () -> quizService.submitForApproval(quiz.getId(), creatorA.getId(), Role.QUIZ_CREATOR));
    }

    @Test
    @DisplayName("Global settings: changing pass_percentage alters ScoreService and persisted history pass/fail evaluation")
    void changingPassPercentageUpdatesEvaluationAndResults() throws Exception {
        SystemSettingsService settings = new SystemSettingsService();
        QuizService quizService = new QuizService();
        ResultService resultService = new ResultService(settings);

        Quiz quiz = new Quiz("Threshold Quiz", "Two-question 75% score test", 10);
        quizService.createQuiz(quiz, creatorA.getId(), Role.QUIZ_CREATOR);

        Question q1 = new Question("Q1 (3 marks)?", 3, "");
        q1.setQuizId(quiz.getId());
        q1.addOption(new Option("Right", 1, true));
        q1.addOption(new Option("Wrong", 2, false));
        quizService.addQuestion(q1, creatorA.getId(), Role.QUIZ_CREATOR);

        Question q2 = new Question("Q2 (1 mark)?", 1, "");
        q2.setQuizId(quiz.getId());
        q2.addOption(new Option("Right", 1, true));
        q2.addOption(new Option("Wrong", 2, false));
        quizService.addQuestion(q2, creatorA.getId(), Role.QUIZ_CREATOR);

        List<Question> questions = quizService.getQuestionsForQuiz(quiz.getId());
        List<Answer> answers75 = List.of(
                new Answer(questions.get(0).getId(), questions.get(0).getCorrectOptionId()),
                new Answer(questions.get(1).getId(), questions.get(1).getOptions().get(1).getId()));

        // At 60% threshold -> 75% passes
        Result passAt60 = resultService.submitTokenizedAttempt(
                quiz, questions, participant.getId(), participant.getName(),
                answers75, 25, false, UUID.randomUUID().toString());
        assertEquals(75.0, passAt60.getPercentage(), 0.001);
        assertTrue(passAt60.isPassed(), "75% should pass when pass_percentage=60");

        // Raise pass_percentage to 80% -> same 75% score now FAILS
        settings.updateSetting(SystemSettingsService.KEY_PASS_PERCENTAGE, "80");
        Result failAt80 = resultService.submitTokenizedAttempt(
                quiz, questions, participant.getId(), participant.getName(),
                answers75, 25, false, UUID.randomUUID().toString());
        assertEquals(75.0, failAt80.getPercentage(), 0.001);
        assertEquals(80.0, failAt80.getPassPercentage(), 0.001);
        assertFalse(failAt80.isPassed(), "75% must fail when pass_percentage=80");
        assertTrue(failAt80.getFeedback().contains("80%"));

        // History queries reflect updated global threshold consistently
        List<Result> history = resultService.getHistory(participant.getId());
        assertFalse(history.get(0).isPassed());

        // Validation rejects invalid pass_percentage values
        assertThrows(DatabaseException.class,
                () -> settings.updateSetting(SystemSettingsService.KEY_PASS_PERCENTAGE, "0"));
        assertThrows(DatabaseException.class,
                () -> settings.updateSetting(SystemSettingsService.KEY_PASS_PERCENTAGE, "120"));
        assertThrows(DatabaseException.class,
                () -> settings.updateSetting(SystemSettingsService.KEY_PASS_PERCENTAGE, "abc"));
    }

    @Test
    @DisplayName("Global settings: disabling timer changes QuizAttemptPanel and ResultService behavior")
    void disablingTimerChangesAttemptAndSubmissionBehavior() throws Exception {
        SystemSettingsService settings = new SystemSettingsService();
        QuizService quizService = new QuizService();
        ResultService resultService = new ResultService(settings);
        AttemptDAO attemptDAO = new AttemptDAOImpl();

        Quiz quiz = new Quiz("Timer Setting Quiz", "One-minute quiz for timer toggle test", 1);
        quizService.createQuiz(quiz, creatorA.getId(), Role.QUIZ_CREATOR);
        Question q = new Question("Timer behavior test?", 1, "");
        q.setQuizId(quiz.getId());
        q.addOption(new Option("True", 1, true));
        q.addOption(new Option("False", 2, false));
        quizService.addQuestion(q, creatorA.getId(), Role.QUIZ_CREATOR);

        List<Question> questions = quizService.getQuestionsForQuiz(quiz.getId());
        List<Answer> answers = List.of(new Answer(questions.get(0).getId(), questions.get(0).getCorrectOptionId()));

        // When timer_enabled=true -> exceeding 60s raises TimeExpiredException & panel starts timer
        QuizAttemptPanel timedPanel = new QuizAttemptPanel(null, participant);
        assertTrue(timedPanel.prepareQuiz(quiz, false));
        assertTrue(timedPanel.isTimerActiveForCurrentAttempt());
        timedPanel.cancelActiveAttempt();

        assertThrows(TimeExpiredException.class, () -> resultService.submitTokenizedAttempt(
                quiz, questions, participant.getId(), participant.getName(),
                answers, 120, false, UUID.randomUUID().toString()));

        // Disable timer globally
        settings.updateSetting(SystemSettingsService.KEY_TIMER_ENABLED, "false");
        assertFalse(settings.isTimerEnabled());

        QuizAttemptPanel untimedPanel = new QuizAttemptPanel(null, participant);
        assertTrue(untimedPanel.prepareQuiz(quiz, false));
        assertFalse(untimedPanel.isTimerActiveForCurrentAttempt(),
                "QuizAttemptPanel must not start countdown timer when timer_enabled=false");
        untimedPanel.cancelActiveAttempt();

        // Submission beyond duration succeeds cleanly as COMPLETED when timer_enabled=false
        Result untimedResult = resultService.submitTokenizedAttempt(
                quiz, questions, participant.getId(), participant.getName(),
                answers, 120, false, UUID.randomUUID().toString());
        assertEquals(100.0, untimedResult.getPercentage(), 0.001);
        QuizAttempt persistedAttempt = attemptDAO.getAttemptsByParticipant(participant.getId()).stream()
                .filter(a -> a.getId() == untimedResult.getAttemptId())
                .findFirst().orElseThrow();
        assertEquals(AttemptStatus.COMPLETED, persistedAttempt.getStatus());

        // Validation rejects non-boolean timer_enabled values
        assertThrows(DatabaseException.class,
                () -> settings.updateSetting(SystemSettingsService.KEY_TIMER_ENABLED, "maybe"));
    }

    @Test
    @DisplayName("Global settings: default_duration_minutes prefills CreateQuizPanel without overriding explicit input; platform_name updates branding")
    void defaultDurationAndPlatformNameIntegration() throws Exception {
        SystemSettingsService settings = new SystemSettingsService();
        settings.updateSetting(SystemSettingsService.KEY_DEFAULT_DURATION, "25");
        settings.updateSetting(SystemSettingsService.KEY_PLATFORM_NAME, "Scholar Academic Portal");

        CreateQuizPanel panel = new CreateQuizPanel(null, creatorA);
        JTextField durationField = findTextFieldWithValue(panel, "25");
        assertTrue(durationField != null, "CreateQuizPanel should prefill configured default_duration_minutes=25");

        // Explicit creator duration must NOT be clobbered on refreshDefaultDurationIfClean()
        durationField.setText("45");
        settings.updateSetting(SystemSettingsService.KEY_DEFAULT_DURATION, "35");
        panel.refreshDefaultDurationIfClean();
        assertEquals("45", durationField.getText(), "Explicit duration must not be overwritten");

        // Branding helper reflects platform_name setting
        String html = WebPages.page("/app", "Test Page", "<p>Hello</p>");
        assertTrue(html.contains("Scholar Academic Portal"));

        // Safe fallback defaults apply when DB is unreachable
        try {
            DatabaseConnection.configure("jdbc:mysql://127.0.0.1:1/unreachable?connectTimeout=100", "bad", "bad");
            SystemSettingsService.invalidateCache();
            assertEquals(SystemSettingsService.DEFAULT_DURATION_MINUTES, settings.getDefaultDurationMinutesOrDefault());
            assertTrue(settings.isTimerEnabled());
            assertEquals(SystemSettingsService.DEFAULT_PASS_PERCENTAGE, settings.getPassPercentage(), 0.001);
            assertEquals(SystemSettingsService.DEFAULT_PLATFORM_NAME, settings.getPlatformName());
        } finally {
            DatabaseConnection.configure(H2_URL, "sa", "");
            SystemSettingsService.invalidateCache();
        }
    }

    private static JTextField findTextFieldWithValue(Container root, String expected) {
        for (Component c : root.getComponents()) {
            if (c instanceof JTextField tf && expected.equals(tf.getText().trim())) {
                return tf;
            }
            if (c instanceof Container child) {
                JTextField found = findTextFieldWithValue(child, expected);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test
    @DisplayName("ScoreService safe fallback: works cleanly without database")
    void scoreServiceUsesInjectedSettingsCleanly() throws Exception {
        SystemSettingsDAO mockDao = new SystemSettingsDAO() {
            @Override
            public String getSettingValue(String key, String defaultValue) {
                return SystemSettingsService.KEY_PASS_PERCENTAGE.equals(key) ? "45" : defaultValue;
            }
            @Override public com.quizplatform.model.SystemSetting getSettingByKey(String key) { return null; }
            @Override public List<com.quizplatform.model.SystemSetting> getAllSettings() { return List.of(); }
            @Override public void saveSetting(String key, String value) {}
            @Override public void updateSetting(com.quizplatform.model.SystemSetting setting) {}
        };
        ScoreService scoreService = new ScoreService(new SystemSettingsService(mockDao));

        Quiz quiz = new Quiz("Injected", "Desc", 10);
        quiz.setId(99);
        Question q = new Question("Q1", 2, "");
        q.setId(1);
        Option o1 = new Option("Yes", 1, true);
        o1.setId(10);
        Option o2 = new Option("No", 2, false);
        o2.setId(11);
        q.addOption(o1);
        q.addOption(o2);

        Question q2 = new Question("Q2", 2, "");
        q2.setId(2);
        Option o3 = new Option("Yes", 1, true);
        o3.setId(20);
        Option o4 = new Option("No", 2, false);
        o4.setId(21);
        q2.addOption(o3);
        q2.addOption(o4);

        QuizAttempt attempt = new QuizAttempt(99, 7);
        attempt.addAnswer(new Answer(1, 10));
        attempt.addAnswer(new Answer(2, 21));

        Result r = scoreService.calculateScore(quiz, List.of(q, q2), attempt);
        assertEquals(50.0, r.getPercentage(), 0.001);
        assertEquals(45.0, r.getPassPercentage(), 0.001);
        assertTrue(r.isPassed());
    }
}
