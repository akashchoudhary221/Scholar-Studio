package com.quizplatform;

import com.quizplatform.dao.QuizDAO;
import com.quizplatform.dao.impl.QuizDAOImpl;
import com.quizplatform.database.DatabaseConnection;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.exception.InvalidUserException;
import com.quizplatform.model.Admin;
import com.quizplatform.model.Answer;
import com.quizplatform.model.Option;
import com.quizplatform.model.Participant;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizCreator;
import com.quizplatform.model.QuizStatus;
import com.quizplatform.model.Result;
import com.quizplatform.model.Role;
import com.quizplatform.model.User;
import com.quizplatform.service.QuizService;
import com.quizplatform.service.ResultService;
import com.quizplatform.service.SystemSettingsService;
import com.quizplatform.service.UserService;
import com.quizplatform.servlet.AdminServlet;
import com.quizplatform.servlet.CreatorServlet;
import com.quizplatform.servlet.LoginServlet;
import com.quizplatform.servlet.QuizServlet;
import com.quizplatform.servlet.ResultServlet;
import com.quizplatform.servlet.WebPages;
import com.quizplatform.util.PasswordUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for the final audit security, lifecycle, validation,
 * and Servlet parity fixes against an isolated in-memory H2 database.
 */
class FinalAuditRegressionTest {

    private static final String H2_URL =
            "jdbc:h2:mem:finalauditdb;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1";

    private static Admin admin;
    private static QuizCreator creator;
    private static Participant participantA;
    private static Participant participantB;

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
        admin = (Admin) userService.createUser(new Admin(0, "Audit Admin", "audit.admin@test.com", "adminpass1"));
        creator = (QuizCreator) userService.createUser(new QuizCreator(0, "Audit Creator", "audit.creator@test.com", "creatorpass1"));
        participantA = (Participant) userService.createUser(new Participant(0, "Student Alpha", "alpha@test.com", "studentpass1"));
        participantB = (Participant) userService.createUser(new Participant(0, "Student Beta", "beta@test.com", "studentpass2"));
    }

    @BeforeEach
    void restoreConnection() {
        DatabaseConnection.configure(H2_URL, "sa", "");
        SystemSettingsService.invalidateCache();
    }

    @Test
    @DisplayName("UserService enforces admin authorization and blocks self-demotion and self-deletion")
    void enforcesAdminSelfProtection() throws Exception {
        UserService userService = new UserService();
        User selfDemote = new Participant(admin.getId(), admin.getName(), admin.getEmail(), "");

        assertThrows(InvalidUserException.class,
                () -> userService.updateUser(selfDemote, admin.getId(), Role.ADMIN),
                "Active admin must not demote own ADMIN role");
        assertThrows(InvalidUserException.class,
                () -> userService.deleteUser(admin.getId(), admin.getId(), Role.ADMIN),
                "Active admin must not delete own account");
        assertThrows(InvalidUserException.class,
                () -> userService.deleteUser(participantB.getId(), creator.getId(), Role.QUIZ_CREATOR),
                "Non-admin must not delete users via authorized service API");

        assertTrue(PasswordUtil.matches("adminpass1", "  " + PasswordUtil.hash("adminpass1").toUpperCase() + " "));
        assertFalse(PasswordUtil.matches("wrongpass", PasswordUtil.hash("adminpass1")));
    }

    @Test
    @DisplayName("QuizService blocks creator edits on PENDING_APPROVAL/APPROVED quizzes and empty approvals")
    void enforcesSubmittedAndApprovedQuizImmutability() throws Exception {
        QuizService quizService = new QuizService();
        Quiz emptyQuiz = new Quiz("Empty Quiz Check", "Must not be approved empty", 10);
        quizService.createQuiz(emptyQuiz, creator.getId(), Role.QUIZ_CREATOR);
        assertThrows(InvalidQuizException.class,
                () -> quizService.approveQuiz(emptyQuiz.getId(), Role.ADMIN),
                "Admin cannot approve a quiz with 0 questions");

        Quiz quiz = new Quiz("Immutable Lifecycle Quiz", "Guards edits after submit", 10);
        quizService.createQuiz(quiz, creator.getId(), Role.QUIZ_CREATOR);
        Question q = buildQuestion(quiz.getId(), "Initial Q?", 2);
        quizService.addQuestion(q, creator.getId(), Role.QUIZ_CREATOR);

        quizService.submitForApproval(quiz.getId(), creator.getId(), Role.QUIZ_CREATOR);
        assertEquals(QuizStatus.PENDING_APPROVAL, quizService.getQuizById(quiz.getId()).getStatus());

        Question loadedQ = quizService.getQuestionsForQuiz(quiz.getId()).get(0);
        Quiz metaEdit = new Quiz("Tampered Title", "Should be rejected", 20);
        metaEdit.setId(quiz.getId());

        assertThrows(InvalidQuizException.class,
                () -> quizService.updateQuiz(metaEdit, creator.getId(), Role.QUIZ_CREATOR));
        assertThrows(InvalidQuizException.class,
                () -> quizService.addQuestion(buildQuestion(quiz.getId(), "Injected Q?", 1), creator.getId(), Role.QUIZ_CREATOR));
        loadedQ.setText("Modified while pending?");
        assertThrows(InvalidQuizException.class,
                () -> quizService.updateQuestion(loadedQ, creator.getId(), Role.QUIZ_CREATOR));
        assertThrows(InvalidQuizException.class,
                () -> quizService.deleteQuestion(loadedQ.getId(), quiz.getId(), creator.getId(), Role.QUIZ_CREATOR));
        assertThrows(InvalidQuizException.class,
                () -> quizService.deleteQuiz(quiz.getId(), creator.getId(), Role.QUIZ_CREATOR));

        // Approved quiz also blocks creator mutation
        quizService.approveQuiz(quiz.getId(), Role.ADMIN);
        assertThrows(InvalidQuizException.class,
                () -> quizService.addQuestion(buildQuestion(quiz.getId(), "After approve?", 1), creator.getId(), Role.QUIZ_CREATOR));

        // Once rejected, creator editing is allowed again
        quizService.rejectQuiz(quiz.getId(), Role.ADMIN);
        loadedQ.setText("Revised after rejection?");
        quizService.updateQuestion(loadedQ, creator.getId(), Role.QUIZ_CREATOR);
        assertEquals("Revised after rejection?", quizService.getQuestionsForQuiz(quiz.getId()).get(0).getText());
    }

    @Test
    @DisplayName("ResultService feedback validates non-blank comments and result ownership match")
    void validatesFeedbackTargets() throws Exception {
        QuizService quizService = new QuizService();
        ResultService resultService = new ResultService();

        Quiz quiz = new Quiz("Feedback Target Quiz", "Tests feedback constraints", 10);
        quizService.createQuiz(quiz, creator.getId(), Role.QUIZ_CREATOR);
        quizService.addQuestion(buildQuestion(quiz.getId(), "Q1?", 2), creator.getId(), Role.QUIZ_CREATOR);
        quizService.submitForApproval(quiz.getId(), creator.getId(), Role.QUIZ_CREATOR);
        quizService.approveQuiz(quiz.getId(), Role.ADMIN);

        Question q = quizService.getQuestionsForQuiz(quiz.getId()).get(0);
        Result result = resultService.submitTokenizedAttempt(
                quiz, List.of(q), participantA.getId(), participantA.getName(),
                List.of(new Answer(q.getId(), q.getCorrectOptionId())), 10, false,
                UUID.randomUUID().toString());

        assertThrows(InvalidQuizException.class,
                () -> resultService.addFeedback(result.getId(), quiz.getId(), participantA.getId(), creator.getId(), "   "),
                "Blank feedback comment must be rejected");
        assertThrows(InvalidQuizException.class,
                () -> resultService.addFeedback(result.getId(), quiz.getId(), participantB.getId(), creator.getId(), "Nice try"),
                "Feedback with mismatched participantId must be rejected");

        resultService.addFeedback(result.getId(), quiz.getId(), participantA.getId(), creator.getId(), "Solid accuracy!");
        assertEquals(1, resultService.getFeedbackForResult(result.getId()).size());
    }

    @Test
    @DisplayName("WebPages escaping/encoding and LoginServlet session fixation protection work properly")
    void webPagesAndLoginSessionRotation() throws Exception {
        assertEquals("a&#39;b&lt;c&gt;&amp;&quot;", WebPages.escape("a'b<c>&\""));
        assertTrue(WebPages.urlEncode("Hello & Welcome!").contains("Hello+%26+Welcome"));

        SessionHolder oldSession = new SessionHolder(null);
        oldSession.attrs.put("stale", "true");
        SessionHolder rotatedSession = new SessionHolder(null);
        AtomicBoolean getSessionCalledAfterInvalidate = new AtomicBoolean(false);

        HttpServletRequest req = (HttpServletRequest) Proxy.newProxyInstance(
                HttpServletRequest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getMethod" -> "POST";
                    case "getParameter" -> switch ((String) args[0]) {
                        case "email" -> participantA.getEmail();
                        case "password" -> "studentpass1";
                        default -> null;
                    };
                    case "getSession" -> {
                        boolean create = args == null || (Boolean) args[0];
                        if (!create) {
                            yield oldSession.invalidated ? null : oldSession.proxy;
                        }
                        getSessionCalledAfterInvalidate.set(true);
                        yield rotatedSession.proxy;
                    }
                    case "getContextPath" -> "/quizplatform";
                    default -> null;
                });

        ResponseCapture resp = new ResponseCapture();
        new LoginServlet().service(req, resp.proxy);

        assertTrue(oldSession.invalidated, "Pre-login session must be invalidated on authentication");
        assertTrue(getSessionCalledAfterInvalidate.get(), "Fresh session must be created after login");
        assertEquals(participantA.getId(), rotatedSession.attrs.get("userId"));
        assertNotNull(rotatedSession.attrs.get(WebPages.CSRF_SESSION_KEY));
        assertNotEquals("true", rotatedSession.attrs.get("stale"));
        assertEquals("/quizplatform/quiz", resp.redirectLocation.get());
    }

    @Test
    @DisplayName("Servlets enforce CSRF, unapproved quiz blocks, admin self-demotion blocks, and ResultServlet access checks")
    void servletsEnforceSecurityAndInputValidation() throws Exception {
        QuizService quizService = new QuizService();
        ResultService resultService = new ResultService();

        Quiz draftQuiz = new Quiz("Draft Only Servlet Quiz", "Not approved", 5);
        quizService.createQuiz(draftQuiz, creator.getId(), Role.QUIZ_CREATOR);
        quizService.addQuestion(buildQuestion(draftQuiz.getId(), "Draft Q?", 1), creator.getId(), Role.QUIZ_CREATOR);

        // Participant must not access or submit unapproved draft quiz via QuizServlet
        QuizServlet quizServlet = new QuizServlet();
        SessionHolder studentSession = new SessionHolder(participantA);
        ResponseCapture unapprovedGet = new ResponseCapture();
        quizServlet.service(buildRequest("GET", Map.of("action", "attempt", "id", String.valueOf(draftQuiz.getId())), studentSession.proxy),
                unapprovedGet.proxy);
        assertEquals(HttpServletResponse.SC_FORBIDDEN, unapprovedGet.status.get());

        String draftToken = UUID.randomUUID().toString();
        studentSession.attrs.put("attemptToken_" + draftQuiz.getId(), draftToken);
        ResponseCapture unapprovedPost = new ResponseCapture();
        quizServlet.service(buildRequest("POST", Map.of("quizId", String.valueOf(draftQuiz.getId()), "submissionToken", draftToken), studentSession.proxy),
                unapprovedPost.proxy);
        assertEquals(HttpServletResponse.SC_FORBIDDEN, unapprovedPost.status.get());

        // AdminServlet CSRF check & self-demotion guard & invalid int guard
        AdminServlet adminServlet = new AdminServlet();
        SessionHolder adminSession = new SessionHolder(admin);
        ResponseCapture missingCsrfAdmin = new ResponseCapture();
        adminServlet.service(buildRequest("POST", Map.of("action", "approve", "quizId", String.valueOf(draftQuiz.getId())), adminSession.proxy),
                missingCsrfAdmin.proxy);
        assertEquals(HttpServletResponse.SC_FORBIDDEN, missingCsrfAdmin.status.get());

        String adminCsrf = WebPages.getOrCreateCsrfToken(adminSession.proxy);
        ResponseCapture selfDemoteResp = new ResponseCapture();
        adminServlet.service(buildRequest("POST", Map.of(
                        "action", "change_role",
                        "tab", "users",
                        "userId", String.valueOf(admin.getId()),
                        "role", "PARTICIPANT",
                        WebPages.CSRF_PARAM, adminCsrf), adminSession.proxy),
                selfDemoteResp.proxy);
        assertNotNull(selfDemoteResp.redirectLocation.get());
        assertTrue(selfDemoteResp.redirectLocation.get().contains("error="));
        assertEquals(Role.ADMIN, new UserService().getUserById(admin.getId()).getRole());

        ResponseCapture badIdResp = new ResponseCapture();
        adminServlet.service(buildRequest("POST", Map.of(
                        "action", "approve",
                        "tab", "approvals",
                        "quizId", "not-a-number",
                        WebPages.CSRF_PARAM, adminCsrf), adminSession.proxy),
                badIdResp.proxy);
        assertNotNull(badIdResp.redirectLocation.get());
        assertTrue(badIdResp.redirectLocation.get().contains("error="));

        // CreatorServlet CSRF guard
        CreatorServlet creatorServlet = new CreatorServlet();
        SessionHolder creatorSession = new SessionHolder(creator);
        ResponseCapture missingCsrfCreator = new ResponseCapture();
        creatorServlet.service(buildRequest("POST", Map.of("action", "delete_quiz", "quizId", String.valueOf(draftQuiz.getId())), creatorSession.proxy),
                missingCsrfCreator.proxy);
        assertEquals(HttpServletResponse.SC_FORBIDDEN, missingCsrfCreator.status.get());

        // ResultServlet direct object lookup + participant isolation
        QuizDAO quizDAO = new QuizDAOImpl();
        quizDAO.updateQuizStatus(draftQuiz.getId(), QuizStatus.APPROVED.name());
        Question q = quizService.getQuestionsForQuiz(draftQuiz.getId()).get(0);
        Result alphaResult = resultService.submitTokenizedAttempt(
                quizService.getQuizById(draftQuiz.getId()), List.of(q),
                participantA.getId(), participantA.getName(),
                List.of(new Answer(q.getId(), q.getCorrectOptionId())), 5, false,
                UUID.randomUUID().toString());

        ResultServlet resultServlet = new ResultServlet();
        SessionHolder betaSession = new SessionHolder(participantB);
        ResponseCapture unauthorizedResultResp = new ResponseCapture();
        resultServlet.service(buildRequest("GET", Map.of("id", String.valueOf(alphaResult.getId())), betaSession.proxy),
                unauthorizedResultResp.proxy);
        assertEquals(HttpServletResponse.SC_NOT_FOUND, unauthorizedResultResp.status.get());

        ResponseCapture ownResultResp = new ResponseCapture();
        resultServlet.service(buildRequest("GET", Map.of("id", String.valueOf(alphaResult.getId())), studentSession.proxy),
                ownResultResp.proxy);
        assertEquals(HttpServletResponse.SC_OK, ownResultResp.status.get());
        assertTrue(ownResultResp.body().contains("Performance Report"));
    }

    private static Question buildQuestion(int quizId, String text, int marks) {
        Question q = new Question(text, marks, "Explanation");
        q.setQuizId(quizId);
        q.addOption(new Option("Correct", 1, true));
        q.addOption(new Option("Incorrect", 2, false));
        return q;
    }

    private static HttpServletRequest buildRequest(String httpMethod, Map<String, String> params, HttpSession session) {
        return (HttpServletRequest) Proxy.newProxyInstance(
                HttpServletRequest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getMethod" -> httpMethod;
                    case "getParameter" -> params.get(args[0]);
                    case "getSession" -> session;
                    case "getContextPath" -> "/quizplatform";
                    default -> null;
                });
    }

    private static final class SessionHolder {
        final Map<String, Object> attrs = new HashMap<>();
        boolean invalidated;
        final HttpSession proxy;

        SessionHolder(User user) {
            if (user != null) {
                attrs.put("userId", user.getId());
                attrs.put("userName", user.getName());
                attrs.put("userEmail", user.getEmail());
                attrs.put("role", user.getRole().name());
            }
            this.proxy = (HttpSession) Proxy.newProxyInstance(
                    HttpSession.class.getClassLoader(),
                    new Class<?>[]{HttpSession.class},
                    (p, method, args) -> switch (method.getName()) {
                        case "getAttribute" -> attrs.get(args[0]);
                        case "setAttribute" -> { attrs.put((String) args[0], args[1]); yield null; }
                        case "removeAttribute" -> { attrs.remove(args[0]); yield null; }
                        case "invalidate" -> { invalidated = true; attrs.clear(); yield null; }
                        default -> null;
                    });
        }
    }

    private static final class ResponseCapture {
        final StringWriter writer = new StringWriter();
        final PrintWriter printWriter = new PrintWriter(writer, true);
        final AtomicInteger status = new AtomicInteger(HttpServletResponse.SC_OK);
        final AtomicReference<String> redirectLocation = new AtomicReference<>();
        final HttpServletResponse proxy = (HttpServletResponse) Proxy.newProxyInstance(
                HttpServletResponse.class.getClassLoader(),
                new Class<?>[]{HttpServletResponse.class},
                (p, method, args) -> switch (method.getName()) {
                    case "getWriter" -> printWriter;
                    case "setStatus" -> { status.set((Integer) args[0]); yield null; }
                    case "sendError" -> { status.set((Integer) args[0]); yield null; }
                    case "sendRedirect" -> { redirectLocation.set((String) args[0]); yield null; }
                    case "setContentType" -> null;
                    default -> null;
                });

        String body() {
            printWriter.flush();
            return writer.toString();
        }
    }
}
