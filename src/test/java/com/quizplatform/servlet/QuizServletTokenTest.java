package com.quizplatform.servlet;

import com.quizplatform.dao.AttemptDAO;
import com.quizplatform.dao.impl.AttemptDAOImpl;
import com.quizplatform.dao.impl.FeedbackDAOImpl;
import com.quizplatform.dao.impl.ResultDAOImpl;
import com.quizplatform.database.DatabaseConnection;
import com.quizplatform.exception.DatabaseException;
import com.quizplatform.model.Answer;
import com.quizplatform.model.Option;
import com.quizplatform.model.Participant;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizCreator;
import com.quizplatform.model.QuizStatus;
import com.quizplatform.model.Result;
import com.quizplatform.model.Role;
import com.quizplatform.service.QuizService;
import com.quizplatform.service.ResultManager;
import com.quizplatform.service.ResultService;
import com.quizplatform.service.ScoreService;
import com.quizplatform.service.SystemSettingsService;
import com.quizplatform.service.UserService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests web submission-token validation and single-JVM duplicate/replay protection
 * in QuizServlet + ResultService against an in-memory H2 database.
 */
class QuizServletTokenTest {

    private static final String H2_URL =
            "jdbc:h2:mem:tokendb;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1";

    private static Participant participant;
    private static Quiz quiz;
    private static Question question;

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
        QuizCreator creator = (QuizCreator) userService.createUser(
                new QuizCreator(0, "Token Creator", "tokencreator@test.com", "secret123"));
        participant = (Participant) userService.createUser(
                new Participant(0, "Token Student", "tokenstudent@test.com", "secret123"));

        QuizService quizService = new QuizService();
        quiz = new Quiz("Token Protection Quiz", "Tests web submission tokens", 10);
        quizService.createQuiz(quiz, creator.getId(), Role.QUIZ_CREATOR);

        question = new Question("Which mechanism prevents replay?", 1, "");
        question.setQuizId(quiz.getId());
        question.addOption(new Option("Submission token", 1, true));
        question.addOption(new Option("None", 2, false));
        quizService.addQuestion(question, creator.getId(), Role.QUIZ_CREATOR);
        quizService.submitForApproval(quiz.getId(), creator.getId(), Role.QUIZ_CREATOR);
        quizService.approveQuiz(quiz.getId(), Role.ADMIN);
        assertEquals(QuizStatus.APPROVED, quizService.getQuizById(quiz.getId()).getStatus());

        question = quizService.getQuestionsForQuiz(quiz.getId()).get(0);
    }

    @Test
    @DisplayName("Web POST rejects missing, blank, invalid, mismatched, and replayed tokens; accepts valid token once")
    void validatesWebSubmissionTokensWithoutUntokenizedFallback() throws Exception {
        QuizServlet servlet = new QuizServlet();
        AttemptDAO attemptDAO = new AttemptDAOImpl();

        HttpSession session = fakeSession(participant);

        // 1. Render attempt form -> generates attemptToken_<quizId> in session
        ResponseCapture getResp = new ResponseCapture();
        servlet.doGet(fakeGetRequest("attempt", quiz.getId(), session), getResp.proxy);
        String activeToken = (String) session.getAttribute("attemptToken_" + quiz.getId());
        assertNotNull(activeToken, "Attempt GET must issue an active session submission token");
        assertTrue(getResp.body().contains("name=\"submissionToken\" value=\"" + activeToken + "\""));

        int initialAttempts = attemptDAO.getAttemptsByParticipant(participant.getId()).size();

        // 2. Missing token must be rejected cleanly (no fallback to session token, no DB write)
        ResponseCapture missingResp = new ResponseCapture();
        servlet.doPost(fakePostRequest(quiz.getId(), null, question.getId(), question.getCorrectOptionId(), session),
                missingResp.proxy);
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, missingResp.status.get());
        assertEquals(initialAttempts, attemptDAO.getAttemptsByParticipant(participant.getId()).size());
        assertEquals(activeToken, session.getAttribute("attemptToken_" + quiz.getId()),
                "Rejected missing-token POST must not silently consume valid session token");

        // 3. Blank token must be rejected
        ResponseCapture blankResp = new ResponseCapture();
        servlet.doPost(fakePostRequest(quiz.getId(), "   ", question.getId(), question.getCorrectOptionId(), session),
                blankResp.proxy);
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, blankResp.status.get());
        assertEquals(initialAttempts, attemptDAO.getAttemptsByParticipant(participant.getId()).size());

        // 4. Non-UUID malformed token must be rejected
        ResponseCapture malformedResp = new ResponseCapture();
        servlet.doPost(fakePostRequest(quiz.getId(), "invalid-token", question.getId(), question.getCorrectOptionId(), session),
                malformedResp.proxy);
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, malformedResp.status.get());
        assertEquals(initialAttempts, attemptDAO.getAttemptsByParticipant(participant.getId()).size());

        // 5. Mismatched valid UUID token must be rejected with 403 Forbidden
        ResponseCapture mismatchedResp = new ResponseCapture();
        servlet.doPost(fakePostRequest(quiz.getId(), UUID.randomUUID().toString(),
                        question.getId(), question.getCorrectOptionId(), session),
                mismatchedResp.proxy);
        assertEquals(HttpServletResponse.SC_FORBIDDEN, mismatchedResp.status.get());
        assertEquals(initialAttempts, attemptDAO.getAttemptsByParticipant(participant.getId()).size());

        // 6. Valid matching token succeeds once and consumes session token
        ResponseCapture validResp = new ResponseCapture();
        servlet.doPost(fakePostRequest(quiz.getId(), activeToken, question.getId(), question.getCorrectOptionId(), session),
                validResp.proxy);
        assertEquals(HttpServletResponse.SC_OK, validResp.status.get());
        assertTrue(validResp.body().contains("Assessment Result"));
        assertNull(session.getAttribute("attemptToken_" + quiz.getId()),
                "Session token must be cleared after successful persistence");
        assertEquals(initialAttempts + 1, attemptDAO.getAttemptsByParticipant(participant.getId()).size());

        // 7. Replaying the previously completed token must be rejected with 409 Conflict and zero duplicate inserts
        ResponseCapture replayResp = new ResponseCapture();
        servlet.doPost(fakePostRequest(quiz.getId(), activeToken, question.getId(), question.getCorrectOptionId(), session),
                replayResp.proxy);
        assertEquals(HttpServletResponse.SC_CONFLICT, replayResp.status.get());
        assertTrue(replayResp.body().contains("Duplicate submission rejected"));
        assertEquals(initialAttempts + 1, attemptDAO.getAttemptsByParticipant(participant.getId()).size());
    }

    @Test
    @DisplayName("Web POST preserves legitimate retry after a transient persistence failure with the same active token")
    void preservesRetryAfterPersistenceFailure() throws Exception {
        SystemSettingsService settings = new SystemSettingsService();
        AttemptDAO realAttemptDAO = new AttemptDAOImpl();
        AtomicBoolean failNextWrite = new AtomicBoolean(true);

        AttemptDAO flakyAttemptDAO = new AttemptDAOImpl() {
            @Override
            public Result submitAttempt(com.quizplatform.model.QuizAttempt attempt, List<Answer> answers, Result result)
                    throws DatabaseException {
                if (failNextWrite.compareAndSet(true, false)) {
                    throw new DatabaseException("Simulated transient connection drop");
                }
                return realAttemptDAO.submitAttempt(attempt, answers, result);
            }
        };

        ResultService flakyResultService = new ResultService(
                flakyAttemptDAO, new ResultDAOImpl(), new FeedbackDAOImpl(),
                new ScoreService(settings), ResultManager.getInstance(), settings);
        QuizServlet servlet = new QuizServlet(new QuizService(), flakyResultService, settings);

        HttpSession session = fakeSession(participant);
        ResponseCapture getResp = new ResponseCapture();
        servlet.doGet(fakeGetRequest("attempt", quiz.getId(), session), getResp.proxy);
        String activeToken = (String) session.getAttribute("attemptToken_" + quiz.getId());
        assertNotNull(activeToken);

        int attemptsBefore = realAttemptDAO.getAttemptsByParticipant(participant.getId()).size();

        // First POST hits transient DB error -> fails gracefully and preserves active session token
        ResponseCapture failedResp = new ResponseCapture();
        servlet.doPost(fakePostRequest(quiz.getId(), activeToken, question.getId(), question.getCorrectOptionId(), session),
                failedResp.proxy);
        assertTrue(failedResp.body().contains("Simulated transient connection drop"));
        assertEquals(activeToken, session.getAttribute("attemptToken_" + quiz.getId()),
                "Session token must remain active after failed persistence so retry is permitted");
        assertEquals(attemptsBefore, realAttemptDAO.getAttemptsByParticipant(participant.getId()).size());

        // Retry POST with the same token succeeds cleanly
        ResponseCapture retryResp = new ResponseCapture();
        servlet.doPost(fakePostRequest(quiz.getId(), activeToken, question.getId(), question.getCorrectOptionId(), session),
                retryResp.proxy);
        assertEquals(HttpServletResponse.SC_OK, retryResp.status.get());
        assertTrue(retryResp.body().contains("Assessment Result"));
        assertNull(session.getAttribute("attemptToken_" + quiz.getId()));
        assertEquals(attemptsBefore + 1, realAttemptDAO.getAttemptsByParticipant(participant.getId()).size());
    }

    private static HttpSession fakeSession(Participant user) {
        Map<String, Object> attrs = new HashMap<>();
        attrs.put("userId", user.getId());
        attrs.put("userName", user.getName());
        attrs.put("role", Role.PARTICIPANT.name());
        return (HttpSession) Proxy.newProxyInstance(
                HttpSession.class.getClassLoader(),
                new Class<?>[]{HttpSession.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAttribute" -> attrs.get(args[0]);
                    case "setAttribute" -> { attrs.put((String) args[0], args[1]); yield null; }
                    case "removeAttribute" -> { attrs.remove(args[0]); yield null; }
                    case "invalidate" -> { attrs.clear(); yield null; }
                    default -> null;
                });
    }

    private static HttpServletRequest fakeGetRequest(String action, int quizId, HttpSession session) {
        Map<String, String> params = Map.of(
                "action", action,
                "id", String.valueOf(quizId));
        return buildRequest(params, session);
    }

    private static HttpServletRequest fakePostRequest(int quizId, String token, int questionId,
                                                      long optionId, HttpSession session) {
        Map<String, String> params = new HashMap<>();
        params.put("quizId", String.valueOf(quizId));
        if (token != null) {
            params.put("submissionToken", token);
        }
        params.put("q_" + questionId, String.valueOf(optionId));
        return buildRequest(params, session);
    }

    private static HttpServletRequest buildRequest(Map<String, String> params, HttpSession session) {
        return (HttpServletRequest) Proxy.newProxyInstance(
                HttpServletRequest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getParameter" -> params.get(args[0]);
                    case "getSession" -> session;
                    case "getContextPath" -> "/quizplatform";
                    default -> null;
                });
    }

    private static final class ResponseCapture {
        final StringWriter writer = new StringWriter();
        final PrintWriter printWriter = new PrintWriter(writer, true);
        final AtomicInteger status = new AtomicInteger(HttpServletResponse.SC_OK);
        final HttpServletResponse proxy = (HttpServletResponse) Proxy.newProxyInstance(
                HttpServletResponse.class.getClassLoader(),
                new Class<?>[]{HttpServletResponse.class},
                (p, method, args) -> switch (method.getName()) {
                    case "getWriter" -> printWriter;
                    case "setStatus" -> { status.set((Integer) args[0]); yield null; }
                    case "sendError" -> { status.set((Integer) args[0]); yield null; }
                    case "setContentType", "sendRedirect" -> null;
                    default -> null;
                });

        String body() {
            printWriter.flush();
            return writer.toString();
        }
    }
}
