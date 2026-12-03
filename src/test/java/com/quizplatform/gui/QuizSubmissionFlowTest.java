package com.quizplatform.gui;

import com.quizplatform.dao.AttemptDAO;
import com.quizplatform.dao.impl.AttemptDAOImpl;
import com.quizplatform.database.DatabaseConnection;
import com.quizplatform.model.AttemptStatus;
import com.quizplatform.model.Option;
import com.quizplatform.model.Participant;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizAttempt;
import com.quizplatform.model.QuizCreator;
import com.quizplatform.model.Result;
import com.quizplatform.model.Role;
import com.quizplatform.service.QuizService;
import com.quizplatform.service.ResultService;
import com.quizplatform.service.SystemSettingsService;
import com.quizplatform.service.UserService;
import com.quizplatform.timer.QuizTimer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JRadioButton;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests for Swing participant quiz submission -> ResultPanel navigation,
 * timer auto-submission, confirmation/timeout race handling, and post-commit error recovery.
 */
class QuizSubmissionFlowTest {

    private static final String H2_URL =
            "jdbc:h2:mem:subflowdb;MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1";

    private static Participant participant;
    private static Quiz quiz;

    @BeforeAll
    static void setUpDatabase() throws Exception {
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
                new QuizCreator(0, "Flow Creator", "flow.creator@subflow.test", "secret123"));
        participant = (Participant) userService.createUser(
                new Participant(0, "Flow Student", "flow.student@subflow.test", "secret123"));

        QuizService quizService = new QuizService();
        quiz = new Quiz("Submission Navigation Quiz", "Tests post-submit ResultPanel flow", 5);
        quizService.createQuiz(quiz, creator.getId(), Role.QUIZ_CREATOR);

        Question q1 = new Question("Which layout switches cards in DashboardFrame?", 2, "CardLayout switches panels.");
        q1.setQuizId(quiz.getId());
        q1.addOption(new Option("CardLayout", 1, true));
        q1.addOption(new Option("FlowLayout", 2, false));
        quizService.addQuestion(q1, creator.getId(), Role.QUIZ_CREATOR);

        quizService.submitForApproval(quiz.getId(), creator.getId(), Role.QUIZ_CREATOR);
        quizService.approveQuiz(quiz.getId(), Role.ADMIN);
    }

    @BeforeEach
    void restoreDbAndDefaults() throws Exception {
        DatabaseConnection.configure(H2_URL, "sa", "");
        SystemSettingsService settings = new SystemSettingsService();
        settings.updateSetting(SystemSettingsService.KEY_TIMER_ENABLED, "true");
        settings.updateSetting(SystemSettingsService.KEY_PASS_PERCENTAGE, "60");
        SystemSettingsService.invalidateCache();
    }

    @Test
    @DisplayName("Manual submission persists result and immediately displays ResultPanel")
    void manualSubmissionPersistsAndDisplaysResult() throws Exception {
        ResultService resultService = new ResultService();
        int beforeCount = resultService.getHistory(participant.getId()).size();

        ScheduledExecutorService modalWatcher = Executors.newSingleThreadScheduledExecutor();
        ParticipantDashboard[] pdRef = new ParticipantDashboard[1];
        try {
            modalWatcher.scheduleAtFixedRate(() -> SwingUtilities.invokeLater(() -> {
                for (Window w : Window.getWindows()) {
                    if (w instanceof JDialog d && d.isShowing() && "Confirm Action".equals(d.getTitle())) {
                        JButton yes = findButton(d, "Yes");
                        if (yes != null) yes.doClick();
                    }
                }
            }), 60, 60, TimeUnit.MILLISECONDS);

            SwingUtilities.invokeAndWait(() -> {
                UIUtil.setupTheme();
                pdRef[0] = new ParticipantDashboard(participant);
                pdRef[0].setSize(1020, 680);
                pdRef[0].setVisible(true);
                pdRef[0].startQuiz(quiz);
            });

            SwingUtilities.invokeAndWait(() -> {
                ParticipantDashboard pd = pdRef[0];
                QuizAttemptPanel attemptPanel = findOfType(pd, QuizAttemptPanel.class);
                assertTrue(attemptPanel.isVisible());
                JRadioButton firstOption = findOfType(attemptPanel, JRadioButton.class);
                assertNotNull(firstOption);
                firstOption.doClick();

                findButton(attemptPanel, "Submit Quiz").doClick();

                ResultPanel resultPanel = findOfType(pd, ResultPanel.class);
                assertEquals("result", pd.getCurrentActiveCard());
                assertTrue(resultPanel.isVisible(), "ResultPanel must be visible immediately after manual submit");
                assertFalse(attemptPanel.isVisible(), "QuizAttemptPanel must no longer be visible");
                assertFalse(attemptPanel.isAttemptInProgress());
            });

            List<Result> history = resultService.getHistory(participant.getId());
            assertEquals(beforeCount + 1, history.size());
            assertEquals(100.0, history.get(0).getPercentage(), 0.001);
        } finally {
            modalWatcher.shutdownNow();
            disposeFrameAndOpenDialogs(pdRef[0]);
        }
    }

    @Test
    @DisplayName("Timer auto-submission persists first, navigates to ResultPanel without pre-submit blocking modal, and uses non-blocking notice")
    void autoSubmissionPersistsAndDisplaysResultWithoutPreSubmitModal() throws Exception {
        ResultService resultService = new ResultService();
        AttemptDAO attemptDAO = new AttemptDAOImpl();
        int beforeCount = resultService.getHistory(participant.getId()).size();

        ParticipantDashboard[] pdRef = new ParticipantDashboard[1];
        AtomicBoolean sawBlockingModalNotice = new AtomicBoolean(false);
        AtomicBoolean sawNonBlockingTimeNotice = new AtomicBoolean(false);
        try {
            SwingUtilities.invokeAndWait(() -> {
                UIUtil.setupTheme();
                pdRef[0] = new ParticipantDashboard(participant);
                pdRef[0].setSize(1020, 680);
                pdRef[0].setVisible(true);
                pdRef[0].startQuiz(quiz);
            });

            QuizAttemptPanel attemptPanel = findOfType(pdRef[0], QuizAttemptPanel.class);
            QuizTimer.QuizTimerListener listener = extractTimerListener(attemptPanel);

            // Execute onTimeExpired() and inspect immediately on EDT: it must not block before submission
            listener.onTimeExpired();
            SwingUtilities.invokeAndWait(() -> {
                ParticipantDashboard pd = pdRef[0];
                ResultPanel resultPanel = findOfType(pd, ResultPanel.class);
                assertEquals("result", pd.getCurrentActiveCard());
                assertTrue(resultPanel.isVisible(), "ResultPanel must display immediately on auto-submit");

                for (Window w : Window.getWindows()) {
                    if (w instanceof JDialog d && d.isShowing() && "Time Expired".equals(d.getTitle())) {
                        if (d.isModal()) {
                            sawBlockingModalNotice.set(true);
                        } else {
                            sawNonBlockingTimeNotice.set(true);
                        }
                        d.dispose();
                    }
                }
            });

            assertFalse(sawBlockingModalNotice.get(), "Time Expired notice must not be a blocking modal dialog");
            assertTrue(sawNonBlockingTimeNotice.get(), "Non-blocking Time Expired notice should appear after navigation");

            List<Result> history = resultService.getHistory(participant.getId());
            assertEquals(beforeCount + 1, history.size());
            QuizAttempt latestAttempt = attemptDAO.getAttemptById(history.get(0).getAttemptId());
            assertEquals(AttemptStatus.AUTO_SUBMITTED, latestAttempt.getStatus());
        } finally {
            disposeFrameAndOpenDialogs(pdRef[0]);
        }
    }

    @Test
    @DisplayName("Timeout during open manual confirmation dialog disposes confirmation, submits once, and displays ResultPanel")
    void timeoutDuringOpenConfirmationDoesNotDuplicateOrLeaveModalStranded() throws Exception {
        ResultService resultService = new ResultService();
        int beforeCount = resultService.getHistory(participant.getId()).size();

        ParticipantDashboard[] pdRef = new ParticipantDashboard[1];
        ScheduledExecutorService timeoutInjector = Executors.newSingleThreadScheduledExecutor();
        AtomicBoolean confirmDialogWasSeen = new AtomicBoolean(false);
        try {
            SwingUtilities.invokeAndWait(() -> {
                UIUtil.setupTheme();
                pdRef[0] = new ParticipantDashboard(participant);
                pdRef[0].setSize(1020, 680);
                pdRef[0].setVisible(true);
                pdRef[0].startQuiz(quiz);
            });

            QuizAttemptPanel attemptPanel = findOfType(pdRef[0], QuizAttemptPanel.class);
            QuizTimer.QuizTimerListener listener = extractTimerListener(attemptPanel);

            // Once "Confirm Action" modal is open, fire timer expiration instead of clicking Yes/No
            AtomicInteger checks = new AtomicInteger(0);
            timeoutInjector.scheduleAtFixedRate(() -> {
                if (checks.get() > 25) return;
                checks.incrementAndGet();
                SwingUtilities.invokeLater(() -> {
                    for (Window w : Window.getWindows()) {
                        if (w instanceof JDialog d && d.isShowing() && "Confirm Action".equals(d.getTitle())) {
                            if (confirmDialogWasSeen.compareAndSet(false, true)) {
                                listener.onTimeExpired();
                            }
                        }
                    }
                });
            }, 80, 80, TimeUnit.MILLISECONDS);

            SwingUtilities.invokeAndWait(() -> {
                findButton(attemptPanel, "Submit Quiz").doClick();
            });

            assertTrue(confirmDialogWasSeen.get(), "Manual confirmation dialog should have opened before timeout");
            SwingUtilities.invokeAndWait(() -> {
                ParticipantDashboard pd = pdRef[0];
                assertEquals("result", pd.getCurrentActiveCard());
                assertTrue(findOfType(pd, ResultPanel.class).isVisible());
                for (Window w : Window.getWindows()) {
                    if (w instanceof JDialog d && d.isShowing()) {
                        assertFalse("Confirm Action".equals(d.getTitle()),
                                "Manual confirmation modal must not remain stranded after timeout");
                        d.dispose();
                    }
                }
            });

            List<Result> history = resultService.getHistory(participant.getId());
            assertEquals(beforeCount + 1, history.size(),
                    "Exactly one submission must be persisted despite confirm/timeout overlap");
        } finally {
            timeoutInjector.shutdownNow();
            disposeFrameAndOpenDialogs(pdRef[0]);
        }
    }

    @Test
    @DisplayName("Post-commit result-rendering RuntimeException is logged and recovers cleanly to My Attempts without losing persisted result")
    void postCommitRenderingExceptionLogsAndRecoversToAttempts() throws Exception {
        ResultService resultService = new ResultService();
        int beforeCount = resultService.getHistory(participant.getId()).size();

        ScheduledExecutorService modalWatcher = Executors.newSingleThreadScheduledExecutor();
        AtomicBoolean sawRecoveryErrorDialog = new AtomicBoolean(false);
        AtomicReference<ParticipantDashboard> pdRef = new AtomicReference<>();

        PrintStream originalErr = System.err;
        ByteArrayOutputStream capturedErr = new ByteArrayOutputStream();
        try {
            System.setErr(new PrintStream(capturedErr, true));

            modalWatcher.scheduleAtFixedRate(() -> SwingUtilities.invokeLater(() -> {
                for (Window w : Window.getWindows()) {
                    if (w instanceof JDialog d && d.isShowing()) {
                        if ("Confirm Action".equals(d.getTitle())) {
                            JButton yes = findButton(d, "Yes");
                            if (yes != null) yes.doClick();
                        } else if ("Error".equals(d.getTitle())) {
                            sawRecoveryErrorDialog.set(true);
                            JButton ok = findButton(d, "OK");
                            if (ok != null) ok.doClick();
                        }
                    }
                }
            }), 60, 60, TimeUnit.MILLISECONDS);

            SwingUtilities.invokeAndWait(() -> {
                UIUtil.setupTheme();
                ParticipantDashboard failingResultDashboard = new ParticipantDashboard(participant) {
                    @Override
                    public void showResult(Result result, Quiz q, List<Question> qs, Map<Integer, Long> selected) {
                        throw new IllegalStateException("Simulated ResultPanel rendering failure");
                    }
                };
                pdRef.set(failingResultDashboard);
                failingResultDashboard.setSize(1020, 680);
                failingResultDashboard.setVisible(true);
                failingResultDashboard.startQuiz(quiz);
            });

            SwingUtilities.invokeAndWait(() -> {
                ParticipantDashboard pd = pdRef.get();
                QuizAttemptPanel attemptPanel = findOfType(pd, QuizAttemptPanel.class);
                findButton(attemptPanel, "Submit Quiz").doClick();

                assertEquals("attempts", pd.getCurrentActiveCard(),
                        "Should fall back to My Attempts instead of stranding on QuizAttemptPanel or showing stale ResultPanel");
                assertFalse(findOfType(pd, ResultPanel.class).isVisible(),
                        "Must not navigate blindly to potentially stale ResultPanel");
                assertTrue(findOfType(pd, PerformanceHistoryPanel.class).isVisible(),
                        "My Attempts panel should be visible");
            });

            assertTrue(sawRecoveryErrorDialog.get(), "User must receive recoverable error notification");
            String errText = capturedErr.toString();
            assertTrue(errText.contains("Simulated ResultPanel rendering failure")
                            && errText.contains("IllegalStateException"),
                    "Post-commit RuntimeException and stack trace must be logged to stderr");

            // Persisted result must still be accessible in My Attempts (and opens cleanly in normal dashboard)
            List<Result> history = resultService.getHistory(participant.getId());
            assertEquals(beforeCount + 1, history.size());
        } finally {
            System.setErr(originalErr);
            modalWatcher.shutdownNow();
            disposeFrameAndOpenDialogs(pdRef.get());
        }
    }

    private static QuizTimer.QuizTimerListener extractTimerListener(QuizAttemptPanel panel) throws Exception {
        Field sessField = QuizAttemptPanel.class.getDeclaredField("attemptSessionId");
        sessField.setAccessible(true);
        long sid = sessField.getLong(panel);
        Method method = QuizAttemptPanel.class.getDeclaredMethod("createTimerListener", long.class);
        method.setAccessible(true);
        return (QuizTimer.QuizTimerListener) method.invoke(panel, sid);
    }

    private static void disposeFrameAndOpenDialogs(ParticipantDashboard pd) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (Window w : Window.getWindows()) {
                if (w instanceof JDialog d && d.isShowing()) {
                    d.dispose();
                }
            }
            if (pd != null) {
                pd.dispose();
            }
        });
    }

    private static <T extends Component> T findOfType(Container root, Class<T> cls) {
        for (Component c : root.getComponents()) {
            if (cls.isInstance(c)) return cls.cast(c);
            if (c instanceof Container ch) {
                T f = findOfType(ch, cls);
                if (f != null) return f;
            }
        }
        return null;
    }

    private static JButton findButton(Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof JButton b && text.equals(b.getText())) return b;
            if (c instanceof Container ch) {
                JButton f = findButton(ch, text);
                if (f != null) return f;
            }
        }
        return null;
    }
}
