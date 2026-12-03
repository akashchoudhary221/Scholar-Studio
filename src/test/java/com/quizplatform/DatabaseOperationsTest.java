package com.quizplatform;

import com.quizplatform.dao.AttemptDAO;
import com.quizplatform.dao.QuestionDAO;
import com.quizplatform.dao.ResultDAO;
import com.quizplatform.dao.impl.AttemptDAOImpl;
import com.quizplatform.dao.impl.QuestionDAOImpl;
import com.quizplatform.dao.impl.ResultDAOImpl;
import com.quizplatform.database.DatabaseConnection;
import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidLoginException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.exception.InvalidUserException;
import com.quizplatform.exception.QuizNotFoundException;
import com.quizplatform.exception.TimeExpiredException;
import com.quizplatform.gui.QuestionManagementPanel;
import com.quizplatform.gui.QuizAttemptPanel;
import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidLoginException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.exception.InvalidUserException;
import com.quizplatform.exception.QuizNotFoundException;
import com.quizplatform.exception.TimeExpiredException;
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
import com.quizplatform.model.User;
import com.quizplatform.service.AuthenticationService;
import com.quizplatform.service.QuizService;
import com.quizplatform.service.ResultManager;
import com.quizplatform.service.ResultService;
import com.quizplatform.service.UserService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DATABASE / JDBC INTEGRATION TEST.
 *
 * Runs the REAL DAO implementations and the REAL database/schema.sql
 * against an in-memory H2 database in MySQL compatibility mode, so the
 * whole persistence layer can be verified without a MySQL server.
 * (The application itself always uses MySQL - see config.properties.)
 *
 * Covered rubric points:
 *  - DAO classes and CRUD operations
 *  - PreparedStatement / ResultSet mapping
 *  - transaction commit during quiz submission
 *  - custom exceptions (invalid user, invalid quiz, time expired, DB failure)
 *  - runtime polymorphism when mapping the role column to Admin/Creator/Participant
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DatabaseOperationsTest {

    private static final String H2_URL =
            "jdbc:h2:mem:quizdb;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1";

    @BeforeAll
    static void setUpDatabase() throws Exception {
        // programmatic override of config.properties (used by tests)
        DatabaseConnection.configure(H2_URL, "sa", "");
        executeSchemaScript();
        try (Connection conn = DatabaseConnection.getConnection();
             Statement statement = conn.createStatement()) {
            statement.execute("INSERT INTO roles (role_id, role_name) VALUES "
                    + "(1, 'ADMIN'), (2, 'QUIZ_CREATOR'), (3, 'PARTICIPANT')");
        }
    }

    /**
     * Executes database/schema.sql on the in-memory database.
     * MySQL specific parts (CREATE DATABASE / USE / ENGINE clause) are skipped.
     */
    private static void executeSchemaScript() throws Exception {
        String raw = Files.readString(Path.of("database", "schema.sql"));
        StringBuilder cleaned = new StringBuilder();
        for (String line : raw.split("\n")) {
            int comment = line.indexOf("--");
            cleaned.append(comment >= 0 ? line.substring(0, comment) : line).append('\n');
        }
        String sql = cleaned.toString().replaceAll("(?i)ENGINE\\s*=[^;]*", "");

        try (Connection conn = DatabaseConnection.getConnection();
             Statement statement = conn.createStatement()) {
            for (String part : sql.split(";")) {
                String stmt = part.trim();
                if (stmt.isEmpty()) {
                    continue;
                }
                String upper = stmt.toUpperCase();
                if (upper.startsWith("CREATE DATABASE") || upper.startsWith("USE ")) {
                    continue;
                }
                statement.execute(stmt);
            }
        }
    }

    @Test
    @Order(1)
    @DisplayName("UserDAO + UserService: full CRUD with validation and duplicate email check")
    void userCrud() throws Exception {
        UserService userService = new UserService();

        // ---- CREATE ----
        Participant participant = new Participant(0, "Test Student",
                "test.student@example.com", "secret123");
        User created = userService.createUser(participant);
        assertTrue(created.getId() > 0, "generated user id expected");

        // ---- READ ----
        User loaded = userService.getUserByEmail("test.student@example.com");
        assertNotNull(loaded);
        assertEquals("Test Student", loaded.getName());
        assertEquals(64, loaded.getPassword().length(), "password must be stored as SHA-256 hash");
        assertFalse(loaded.getPassword().contains("secret123"));
        // Demonstrates runtime polymorphism: role column -> concrete class
        assertTrue(loaded instanceof Participant, "role PARTICIPANT must be mapped to Participant");
        assertEquals(Role.PARTICIPANT, loaded.getRole());

        // ---- VALIDATION / CUSTOM EXCEPTIONS ----
        assertThrows(InvalidUserException.class, () -> userService.createUser(
                new Participant(0, "Duplicate", "test.student@example.com", "secret123")),
                "duplicate email must be rejected");
        assertThrows(InvalidUserException.class, () -> userService.createUser(
                new Participant(0, "Bad Email", "not-an-email", "secret123")),
                "invalid email must be rejected");
        assertThrows(InvalidUserException.class, () -> userService.createUser(
                new Participant(0, "", "ok@example.com", "secret123")),
                "empty name must be rejected");
        assertThrows(InvalidUserException.class, () -> userService.createUser(
                new Participant(0, "Weak", "weak@example.com", "123")),
                "weak password must be rejected");

        // ---- UPDATE ----
        loaded.setName("Renamed Student");
        userService.updateUser(loaded);
        assertEquals("Renamed Student", userService.getUserById(loaded.getId()).getName());

        List<User> allUsers = userService.getAllUsers();
        assertTrue(allUsers.stream().anyMatch(u -> u.getId() == loaded.getId()));

        // ---- DELETE ----
        userService.deleteUser(loaded.getId());
        assertNull(userService.getUserById(loaded.getId()));
    }

    @Test
    @Order(2)
    @DisplayName("AuthenticationService: successful login + InvalidLoginException cases")
    void authenticationFlow() throws Exception {
        UserService userService = new UserService();
        AuthenticationService auth = new AuthenticationService();

        userService.createUser(new Participant(0, "Auth User",
                "auth.user@example.com", "password123"));

        // successful login - returns a polymorphic User object
        User user = auth.login("auth.user@example.com", "password123");
        assertTrue(user instanceof Participant);
        assertTrue(user.isLoggedIn());

        // custom exception: wrong password
        InvalidLoginException wrongPassword = assertThrows(InvalidLoginException.class,
                () -> auth.login("auth.user@example.com", "wrongPassword"));
        assertTrue(wrongPassword.getMessage().contains("Incorrect password"));

        // custom exception: unknown email
        assertThrows(InvalidLoginException.class,
                () -> auth.login("ghost@example.com", "password123"));

        // custom exception: empty input
        assertThrows(InvalidLoginException.class, () -> auth.login("", "password123"));

        auth.logout(user);
        assertFalse(user.isLoggedIn());
    }

    @Test
    @Order(3)
    @DisplayName("QuizService: validation, question storage and approval workflow")
    void quizWorkflow() throws Exception {
        UserService userService = new UserService();
        QuizService quizService = new QuizService();

        QuizCreator creator = (QuizCreator) userService.createUser(
                new QuizCreator(0, "Flow Creator", "flow.creator@example.com", "creatorpass"));
        assertTrue(creator instanceof QuizCreator);

        // ---- invalid quiz input -> InvalidQuizException ----
        assertThrows(InvalidQuizException.class, () -> quizService.createQuiz(
                new Quiz("", "description", 10)), "empty title must be rejected");
        assertThrows(InvalidQuizException.class, () -> quizService.createQuiz(
                new Quiz("Valid Title", "description", 0)), "duration 0 must be rejected");
        assertThrows(InvalidQuizException.class, () -> quizService.createQuiz(
                new Quiz("Valid Title", "description", 9999)), "duration too large must be rejected");
        assertThrows(InvalidQuizException.class, () -> quizService.createQuiz(
                new Quiz("Valid Title", "", 10)), "empty description must be rejected");

        // ---- create ----
        Quiz quiz = new Quiz("H2 Integration Quiz", "Used by the database test", 10);
        quiz.setCreatedBy(creator.getId());
        quizService.createQuiz(quiz);
        assertTrue(quiz.getId() > 0);
        assertEquals(QuizStatus.DRAFT, quiz.getStatus());

        // ---- submit without questions -> custom exception ----
        assertThrows(InvalidQuizException.class, () -> quizService.submitForApproval(quiz.getId()));

        // ---- invalid questions ----
        Question noCorrect = new Question("No correct option?", 1, "");
        noCorrect.setQuizId(quiz.getId());
        noCorrect.addOption(new Option("A", 1, false));
        noCorrect.addOption(new Option("B", 2, false));
        assertThrows(InvalidQuizException.class, () -> quizService.addQuestion(noCorrect));

        Question onlyOneOption = new Question("Only one option?", 1, "");
        onlyOneOption.setQuizId(quiz.getId());
        onlyOneOption.addOption(new Option("Only", 1, true));
        assertThrows(InvalidQuizException.class, () -> quizService.addQuestion(onlyOneOption));

        // ---- valid question with options ----
        Question valid = new Question("What is 2 + 2 ?", 2, "Basic arithmetic");
        valid.setQuizId(quiz.getId());
        valid.addOption(new Option("3", 1, false));
        valid.addOption(new Option("4", 2, true));
        valid.addOption(new Option("5", 3, false));
        quizService.addQuestion(valid);
        assertTrue(valid.getId() > 0);

        List<Question> questions = quizService.getQuestionsForQuiz(quiz.getId());
        assertEquals(1, questions.size());
        assertEquals(3, questions.get(0).getOptions().size());
        assertTrue(questions.get(0).getOptions().get(1).isCorrect(), "correct flag must persist");
        assertEquals(2, quizService.getQuizById(quiz.getId()).getTotalMarks(),
                "total marks must be recomputed");

        // ---- approval workflow ----
        quizService.submitForApproval(quiz.getId());
        assertEquals(QuizStatus.PENDING_APPROVAL, quizService.getQuizById(quiz.getId()).getStatus());

        quizService.approveQuiz(quiz.getId());
        assertEquals(QuizStatus.APPROVED, quizService.getQuizById(quiz.getId()).getStatus());
        assertTrue(quizService.getApprovedQuizzes().stream().anyMatch(q -> q.getId() == quiz.getId()),
                "approved quiz must be visible to participants");

        quizService.rejectQuiz(quiz.getId());
        assertEquals(QuizStatus.REJECTED, quizService.getQuizById(quiz.getId()).getStatus());
        assertFalse(quizService.getApprovedQuizzes().stream().anyMatch(q -> q.getId() == quiz.getId()));

        // ---- custom exception: missing quiz ----
        assertThrows(QuizNotFoundException.class, () -> quizService.getQuizByIdOrThrow(999999));
    }

    @Test
    @Order(4)
    @DisplayName("ResultService: transactional submission, score calculation and history")
    void submissionTransactionAndScores() throws Exception {
        UserService userService = new UserService();
        QuizService quizService = new QuizService();
        ResultService resultService = new ResultService();
        AttemptDAO attemptDAO = new AttemptDAOImpl();

        QuizCreator creator = (QuizCreator) userService.getUserByEmail("flow.creator@example.com");
        Participant participant = (Participant) userService.createUser(
                new Participant(0, "Submission User", "submit.user@example.com", "password123"));

        Quiz quiz = new Quiz("Transaction Quiz", "commit / rollback demo", 10);
        quiz.setCreatedBy(creator.getId());
        quizService.createQuiz(quiz);

        // two questions, each worth 1 mark
        Question first = new Question("First question?", 1, "");
        first.setQuizId(quiz.getId());
        first.addOption(new Option("wrong", 1, false));
        first.addOption(new Option("right", 2, true));
        quizService.addQuestion(first);

        Question second = new Question("Second question?", 1, "");
        second.setQuizId(quiz.getId());
        second.addOption(new Option("right", 1, true));
        second.addOption(new Option("wrong", 2, false));
        quizService.addQuestion(second);

        List<Question> questions = quizService.getQuestionsForQuiz(quiz.getId());
        long correctOfFirst = questions.get(0).getCorrectOptionId();
        long correctOfSecond = questions.get(1).getCorrectOptionId();

        int submissionsBefore = ResultManager.getInstance().getTotalSubmissions();

        // ---- successful submission: both answers correct ----
        List<Answer> answers = List.of(
                new Answer(questions.get(0).getId(), correctOfFirst),
                new Answer(questions.get(1).getId(), correctOfSecond));
        Result result = resultService.submitAttempt(quiz, questions, participant.getId(),
                participant.getName(), answers, 60, false);

        assertTrue(result.getId() > 0, "result must be persisted inside the transaction");
        assertEquals(2, result.getCorrectAnswers());
        assertEquals(0, result.getIncorrectAnswers());
        assertEquals(100.0, result.getPercentage(), 0.001);
        assertEquals(2, result.getTotalMarks());
        assertEquals(2, result.getObtainedMarks());

        // synchronized ResultManager must see the new submission
        assertEquals(submissionsBefore + 1, ResultManager.getInstance().getTotalSubmissions());

        // ---- everything is stored (attempt + answers + result) ----
        assertTrue(resultService.getHistory(participant.getId()).stream()
                .anyMatch(r -> r.getId() == result.getId()));
        assertFalse(attemptDAO.getAttemptsByParticipant(participant.getId()).isEmpty());
        assertEquals(2, attemptDAO.getAnswersByAttempt(result.getAttemptId()).size());

        // ---- partial answers (one question skipped) ----
        List<Answer> partial = List.of(
                new Answer(questions.get(0).getId(), correctOfFirst),
                new Answer(questions.get(1).getId(), -1L));
        Result partialResult = resultService.submitAttempt(quiz, questions, participant.getId(),
                participant.getName(), partial, 30, false);
        assertEquals(1, partialResult.getAttemptedQuestions());
        assertEquals(1, partialResult.getCorrectAnswers());
        assertEquals(50.0, partialResult.getPercentage(), 0.001);

        // ---- custom exceptions ----
        assertThrows(InvalidQuizException.class, () -> resultService.submitAttempt(
                quiz, questions, participant.getId(), participant.getName(), List.of(), 10, false),
                "empty answer list must be rejected");
        assertThrows(TimeExpiredException.class, () -> resultService.submitAttempt(
                quiz, questions, participant.getId(), participant.getName(), answers, 601, false),
                "time beyond the duration must be rejected");
        assertThrows(InvalidQuizException.class, () -> resultService.submitAttempt(
                quiz, List.of(), participant.getId(), participant.getName(), answers, 10, false),
                "quiz without questions must be rejected");

        // average of the shared synchronized statistics stays consistent
        assertTrue(ResultManager.getInstance().getAveragePercentage() >= 0);
    }

    @Test
    @Order(5)
    @DisplayName("Database failures are wrapped in DatabaseException (never silent)")
    void databaseFailureIsReported() {
        try {
            // point the configuration to a MySQL server that does not exist
            DatabaseConnection.configure(
                    "jdbc:mysql://127.0.0.1:1/fail?connectTimeout=300&socketTimeout=300", "bad", "bad");
            assertThrows(DatabaseException.class, DatabaseConnection::getConnection,
                    "connection failure must raise DatabaseException");
        } finally {
            // restore the in-memory configuration for any later test
            DatabaseConnection.configure(H2_URL, "sa", "");
        }
    }

    @Test
    @Order(6)
    @DisplayName("QuestionManagementPanel + QuestionDAOImpl.getQuestionById(): A/B/C/D correct selection persists and loads options")
    void questionAuthoringSupportsAllFourPositionsAndGetQuestionByIdLoadsOptions() throws Exception {
        UserService userService = new UserService();
        QuizService quizService = new QuizService();
        QuestionDAO questionDAO = new QuestionDAOImpl();

        QuizCreator creator = (QuizCreator) userService.getUserByEmail("flow.creator@example.com");
        Quiz quiz = new Quiz("Option A-D Authoring Quiz", "Verifies A, B, C, D selection", 10);
        quiz.setCreatedBy(creator.getId());
        quizService.createQuiz(quiz);

        List<String> choices = List.of("Choice Alpha", "Choice Beta", "Choice Gamma", "Choice Delta");

        for (int correctIdx = 0; correctIdx < 4; correctIdx++) {
            Question built = QuestionManagementPanel.buildQuestion(
                    quiz.getId(), 0,
                    "Question with correct option " + (char) ('A' + correctIdx),
                    2, "Explanation " + correctIdx, choices, correctIdx);

            long correctCount = built.getOptions().stream().filter(Option::isCorrect).count();
            assertEquals(1, correctCount, "Exactly one option must be marked correct in memory");
            assertEquals(correctIdx + 1, built.getCorrectOption().getOptionOrder());

            quizService.addQuestion(built);

            Question loadedById = questionDAO.getQuestionById(built.getId());
            assertNotNull(loadedById, "getQuestionById must return the saved question");
            assertEquals(4, loadedById.getOptions().size(),
                    "getQuestionById must load all 4 options");
            long dbCorrectCount = loadedById.getOptions().stream().filter(Option::isCorrect).count();
            assertEquals(1, dbCorrectCount, "Exactly one option must be persisted as correct");
            assertEquals(correctIdx + 1, loadedById.getCorrectOption().getOptionOrder(),
                    "Persisted correct option order must match selected A/B/C/D index");
        }

        assertNull(questionDAO.getQuestionById(999999), "Missing question id must return null");
    }

    @Test
    @Order(7)
    @DisplayName("QuizAttemptPanel timer lifecycle + ResultDAO duplicate attempt prevention")
    void quizAttemptPanelLifecycleAndDuplicatePrevention() throws Exception {
        UserService userService = new UserService();
        QuizService quizService = new QuizService();
        ResultDAO resultDAO = new ResultDAOImpl();

        QuizCreator creator = (QuizCreator) userService.getUserByEmail("flow.creator@example.com");
        Participant participant = (Participant) userService.getUserByEmail("submit.user@example.com");

        Quiz emptyQuiz = new Quiz("Empty Quiz", "No questions yet", 5);
        emptyQuiz.setCreatedBy(creator.getId());
        quizService.createQuiz(emptyQuiz);

        Quiz quizWithQ = new Quiz("Lifecycle Quiz", "Tests timer start and cancellation", 5);
        quizWithQ.setCreatedBy(creator.getId());
        quizService.createQuiz(quizWithQ);
        Question q = new Question("Generic List<String> question?", 1, "Uses generics");
        q.setQuizId(quizWithQ.getId());
        q.addOption(new Option("Yes", 1, true));
        q.addOption(new Option("No", 2, false));
        quizService.addQuestion(q);

        QuizAttemptPanel attemptPanel = new QuizAttemptPanel(null, participant);
        assertFalse(attemptPanel.isAttemptInProgress(), "Fresh panel should not have active attempt");

        // Starting an empty quiz must return false and stay inactive
        assertFalse(attemptPanel.prepareQuiz(emptyQuiz, false));
        assertFalse(attemptPanel.isAttemptInProgress());

        // Starting a valid quiz starts timer and marks attempt active
        assertTrue(attemptPanel.prepareQuiz(quizWithQ));
        assertTrue(attemptPanel.isAttemptInProgress());

        // Starting again cancels prior timer cleanly and remains active
        assertTrue(attemptPanel.prepareQuiz(quizWithQ));
        assertTrue(attemptPanel.isAttemptInProgress());

        // Cancelling (e.g., navigation away or logout) stops timer and clears active state
        attemptPanel.cancelActiveAttempt();
        assertFalse(attemptPanel.isAttemptInProgress());

        // Duplicate result for the same attempt_id is rejected by DB unique constraint
        Result existing = resultDAO.getResultsByParticipant(participant.getId()).get(0);
        Result duplicate = new Result();
        duplicate.setAttemptId(existing.getAttemptId());
        duplicate.setQuizId(existing.getQuizId());
        duplicate.setParticipantId(existing.getParticipantId());
        duplicate.setTotalQuestions(1);
        duplicate.setAttemptedQuestions(1);
        duplicate.setCorrectAnswers(1);
        duplicate.setIncorrectAnswers(0);
        duplicate.setTotalMarks(1);
        duplicate.setObtainedMarks(1);
        duplicate.setPercentage(100.0);
        duplicate.setTimeTakenSeconds(10);
        assertThrows(DatabaseException.class, () -> resultDAO.saveResult(duplicate),
                "Duplicate result for the same attempt_id must be rejected");
    }

    @Test
    @Order(8)
    @DisplayName("ResultService: idempotent submission prevents duplicate results while allowing multiple legitimate attempts")
    void serviceLevelIdempotencyAndMultipleAttempts() throws Exception {
        UserService userService = new UserService();
        QuizService quizService = new QuizService();
        AttemptDAO attemptDAO = new AttemptDAOImpl();
        ResultService serviceA = new ResultService();
        ResultService serviceB = new ResultService();

        QuizCreator creator = (QuizCreator) userService.getUserByEmail("flow.creator@example.com");
        Participant participant = (Participant) userService.createUser(
                new Participant(0, "Idempotency User", "idemp.user@example.com", "password123"));

        Quiz quiz = new Quiz("Idempotency Quiz", "Verifies duplicate and multi-attempt handling", 10);
        quiz.setCreatedBy(creator.getId());
        quizService.createQuiz(quiz);

        Question q1 = new Question("2 + 2 = ?", 2, "Math");
        q1.setQuizId(quiz.getId());
        q1.addOption(new Option("3", 1, false));
        q1.addOption(new Option("4", 2, true));
        quizService.addQuestion(q1);

        List<Question> questions = quizService.getQuestionsForQuiz(quiz.getId());
        long correctOptionId = questions.get(0).getCorrectOptionId();
        List<Answer> correctAnswers = List.of(new Answer(questions.get(0).getId(), correctOptionId));

        // 1. Sequential duplicate submission (e.g., repeated HTTP POST or double submit)
        String token1 = UUID.randomUUID().toString();
        int statsBefore = ResultManager.getInstance().getTotalSubmissions();

        Result first = serviceA.submitAttempt(quiz, questions, participant.getId(),
                participant.getName(), correctAnswers, 45, false, token1);
        Result replay = serviceB.submitAttempt(quiz, questions, participant.getId(),
                participant.getName(), correctAnswers, 0, false, token1);

        assertEquals(first.getId(), replay.getId(), "Replay must return the same result id");
        assertEquals(first.getAttemptId(), replay.getAttemptId(), "Replay must return the same attempt id");
        assertEquals(1, serviceA.getHistory(participant.getId()).size(),
                "Repeated submission of the same token must persist only one result");
        assertEquals(1, attemptDAO.getAttemptsByParticipant(participant.getId()).size(),
                "Repeated submission of the same token must persist only one attempt");
        assertEquals(statsBefore + 1, ResultManager.getInstance().getTotalSubmissions(),
                "ResultManager must count the attempt only once");

        // 2. Concurrent overlapping submission requests for the same attempt token
        String concurrentToken = UUID.randomUUID().toString();
        int threadCount = 4;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch ready = new CountDownLatch(threadCount);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Result>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            final boolean timedOut = (i % 2 == 1);
            Callable<Result> task = () -> {
                ready.countDown();
                go.await();
                return new ResultService().submitAttempt(quiz, questions, participant.getId(),
                        participant.getName(), correctAnswers, 60, timedOut, concurrentToken);
            };
            futures.add(pool.submit(task));
        }

        ready.await();
        go.countDown();

        List<Result> concurrentResults = new ArrayList<>();
        for (Future<Result> future : futures) {
            concurrentResults.add(future.get());
        }
        pool.shutdown();

        int expectedResultId = concurrentResults.get(0).getId();
        int expectedAttemptId = concurrentResults.get(0).getAttemptId();
        for (Result r : concurrentResults) {
            assertEquals(expectedResultId, r.getId(), "All concurrent callers must receive the same result");
            assertEquals(expectedAttemptId, r.getAttemptId(), "All concurrent callers must share one attempt");
        }
        assertEquals(2, serviceA.getHistory(participant.getId()).size(),
                "Concurrent overlapping requests must create only one additional result");
        assertEquals(statsBefore + 2, ResultManager.getInstance().getTotalSubmissions(),
                "ResultManager must increment once for the concurrent submission");

        // 3. Failed validation does not poison token; retry (e.g., TimeExpiredException fallback) succeeds
        String retryToken = UUID.randomUUID().toString();
        assertThrows(TimeExpiredException.class, () -> serviceA.submitAttempt(
                quiz, questions, participant.getId(), participant.getName(),
                correctAnswers, 601, false, retryToken));
        Result autoSubmitted = serviceA.submitAttempt(
                quiz, questions, participant.getId(), participant.getName(),
                correctAnswers, 600, true, retryToken);
        assertEquals(AttemptStatus.AUTO_SUBMITTED,
                attemptDAO.getAttemptById(autoSubmitted.getAttemptId()).getStatus());
        assertEquals(100.0, autoSubmitted.getPercentage(), 0.001);

        // 4. Legitimate new attempt on the same quiz with a fresh token succeeds cleanly
        String newAttemptToken = UUID.randomUUID().toString();
        long wrongOptionId = questions.get(0).getOptions().stream()
                .filter(o -> !o.isCorrect()).findFirst().orElseThrow().getId();
        Result fourth = serviceA.submitAttempt(quiz, questions, participant.getId(),
                participant.getName(), List.of(new Answer(questions.get(0).getId(), wrongOptionId)),
                30, false, newAttemptToken);
        assertTrue(fourth.getAttemptId() > autoSubmitted.getAttemptId());
        assertEquals(0.0, fourth.getPercentage(), 0.001);
        assertEquals(4, serviceA.getHistory(participant.getId()).size(),
                "All 4 distinct legitimate attempts must be preserved in history");
    }
}
