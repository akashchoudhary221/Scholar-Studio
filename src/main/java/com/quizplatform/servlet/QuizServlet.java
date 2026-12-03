package com.quizplatform.servlet;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.exception.TimeExpiredException;
import com.quizplatform.model.Answer;
import com.quizplatform.model.Option;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.Result;
import com.quizplatform.service.QuizService;
import com.quizplatform.service.ResultService;
import com.quizplatform.service.SystemSettingsService;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Web version of the quiz flow:
 *   GET  /quiz                 -> list of approved quizzes
 *   GET  /quiz?action=attempt  -> shows the questions as an HTML form
 *   POST /quiz                 -> stores the attempt in ONE JDBC transaction
 *   GET  /quiz?action=logout   -> ends the session
 */
@WebServlet(name = "QuizServlet", urlPatterns = {"/quiz"})
public class QuizServlet extends HttpServlet {

    private final QuizService quizService;
    private final ResultService resultService;
    private final SystemSettingsService settingsService;

    public QuizServlet() {
        this(new SystemSettingsService());
    }

    private QuizServlet(SystemSettingsService settingsService) {
        this(new QuizService(), new ResultService(settingsService), settingsService);
    }

    public QuizServlet(QuizService quizService, ResultService resultService, SystemSettingsService settingsService) {
        this.quizService = quizService;
        this.resultService = resultService;
        this.settingsService = settingsService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        String action = request.getParameter("action");
        if (action == null) {
            action = "list";
        }
        switch (action) {
            case "logout":
                session.invalidate();
                response.sendRedirect(request.getContextPath() + "/login");
                break;
            case "attempt":
                renderAttemptForm(request, response);
                break;
            default:
                renderQuizList(request, response);
        }
    }

    private void renderQuizList(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();
        String context = request.getContextPath();
        String userName = (String) request.getSession().getAttribute("userName");

        StringBuilder rows = new StringBuilder();
        boolean hasQuizzes = false;
        try {
            List<Quiz> quizzes = quizService.getApprovedQuizzes();
            hasQuizzes = !quizzes.isEmpty();
            for (Quiz quiz : quizzes) {
                rows.append("<tr>")
                        .append("<td class=\"mono\">#").append(quiz.getId()).append("</td>")
                        .append("<td><strong>").append(WebPages.escape(quiz.getTitle())).append("</strong><br>")
                        .append("<small style=\"color: var(--text-muted);\">").append(WebPages.escape(quiz.getDescription())).append("</small></td>")
                        .append("<td class=\"mono\">").append(quiz.getDurationMinutes()).append(" min</td>")
                        .append("<td class=\"mono\">").append(quiz.getTotalMarks()).append(" pts</td>")
                        .append("<td><a class=\"button small\" href=\"").append(context)
                        .append("/quiz?action=attempt&id=").append(quiz.getId())
                        .append("\">Start Quiz</a></td>")
                        .append("</tr>");
            }
        } catch (DatabaseException e) {
            rows.append("<tr><td colspan=\"5\">")
                    .append(WebPages.escape(e.getMessage())).append("</td></tr>");
            hasQuizzes = true;
        }

        boolean timerEnabled = settingsService.isTimerEnabled();
        String noticeText = timerEnabled
                ? "Timed evaluations run with a live countdown timer, A-D choices, and automatic submission when time expires."
                : "Countdown timers are currently disabled by platform settings. Approved quizzes run in untimed mode.";

        String catalogBlock = hasQuizzes
                ? WebPages.tableWrap("<table><thead><tr><th>ID</th><th>Quiz Details</th><th>Duration</th>"
                        + "<th>Total Marks</th><th>Action</th></tr></thead><tbody>" + rows + "</tbody></table>")
                : WebPages.emptyState("No Approved Quizzes Available",
                        "Check back soon once administrators approve newly authored assessments.");

        String body = "<section class=\"card card-accent-participant\">"
                + WebPages.sectionHeader("01", "Available Quizzes",
                        "Welcome back, " + String.valueOf(userName) + " — select an approved quiz below to begin",
                        "<a class=\"button secondary\" href=\"" + context + "/result\">My Attempts</a>")
                + catalogBlock
                + "<div class=\"alert warning\" style=\"margin-top: 18px; margin-bottom: 0;\">"
                + "<span class=\"badge\">INFO</span><span>" + WebPages.escape(noticeText) + "</span></div>"
                + "</section>";
        out.print(WebPages.page(request, "Available Quizzes", body));
    }

    private void renderAttemptForm(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();
        String context = request.getContextPath();

        int quizId;
        try {
            quizId = Integer.parseInt(request.getParameter("id"));
        } catch (NumberFormatException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid quiz id");
            return;
        }

        try {
            Quiz quiz = quizService.getQuizById(quizId);
            if (quiz == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Quiz not found");
                return;
            }
            if (!quiz.isApproved()) {
                rejectPost(request, response, out, context, HttpServletResponse.SC_FORBIDDEN,
                        "Quiz is not approved for participant attempts.");
                return;
            }
            if (!quiz.isApproved()) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN,
                        "Quiz is not approved for participant attempts.");
                return;
            }
            List<Question> questions = quizService.getQuestionsForQuiz(quizId);
            if (questions.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Quiz not found or contains no questions");
                return;
            }

            HttpSession session = request.getSession(true);
            String submissionToken = UUID.randomUUID().toString();
            session.setAttribute("attemptStart_" + quizId, System.currentTimeMillis());
            session.setAttribute("attemptToken_" + quizId, submissionToken);

            boolean timerEnabled = settingsService.isTimerEnabled();
            int totalSeconds = quiz.getDurationMinutes() * 60;

            StringBuilder html = new StringBuilder();
            if (timerEnabled) {
                html.append("<div id=\"timerBanner\" class=\"timer-banner\">")
                        .append("  <div>")
                        .append("    <strong>Time Remaining: </strong>")
                        .append("    <span id=\"timerDisplay\" class=\"timer-readout\">")
                        .append(String.format("%02d:00", quiz.getDurationMinutes())).append("</span>")
                        .append("  </div>")
                        .append("  <span id=\"timerNote\" style=\"font-size:12px; color:#CBD5E1;\">Auto-submits automatically when timer expires</span>")
                        .append("</div>");
            } else {
                html.append("<div id=\"timerBanner\" class=\"timer-banner untimed\">")
                        .append("  <div>")
                        .append("    <strong>Timer Status: </strong>")
                        .append("    <span id=\"timerDisplay\" class=\"timer-readout\">Untimed</span>")
                        .append("  </div>")
                        .append("  <span style=\"font-size:12px; color:#CBD5E1;\">Timer disabled by system settings &mdash; submit when ready</span>")
                        .append("</div>");
            }
            html.append("<section class=\"card card-accent-participant\">")
                    .append(WebPages.sectionHeader("01", quiz.getTitle(),
                            (timerEnabled ? "Duration: " + quiz.getDurationMinutes() + " min  •  " : "Untimed Mode  •  ")
                                    + "Total Marks: " + quiz.getTotalMarks() + " pts  •  " + questions.size() + " Questions",
                            null))
                    .append("<form id=\"quizForm\" method=\"post\" action=\"").append(context).append("/quiz\" onsubmit=\"return confirm('Submit your quiz answers now?');\">")
                    .append("<input type=\"hidden\" name=\"quizId\" value=\"").append(quizId).append("\">")
                    .append("<input type=\"hidden\" name=\"submissionToken\" value=\"").append(WebPages.escape(submissionToken)).append("\">");

            int number = 1;
            for (Question question : questions) {
                html.append("<div class=\"question-block\">")
                        .append("<div class=\"question-block-head\">")
                        .append("  <span class=\"mono\" style=\"font-weight:700; color:var(--primary);\">Question ")
                        .append(number++).append(" of ").append(questions.size()).append("</span>")
                        .append("  <span class=\"badge badge-participant\">").append(question.getMarks()).append(" Mark(s)</span>")
                        .append("</div>")
                        .append("<p style=\"font-size: 15px; margin-bottom: 12px;\">").append(WebPages.escape(question.getText())).append("</p>")
                        .append("<div class=\"options-group\">");

                for (Option option : question.getOptions()) {
                    html.append("<label class=\"option-card\">")
                            .append("<input type=\"radio\" name=\"q_").append(question.getId())
                            .append("\" value=\"").append(option.getId()).append("\">")
                            .append("<span><strong>(").append(option.getLetter()).append(")</strong> ")
                            .append(WebPages.escape(option.getOptionText()))
                            .append("</span></label>");
                }
                html.append("</div></div>");
            }

            html.append("<div class=\"form-actions\">")
                    .append("<button type=\"submit\">Submit Quiz Evaluation</button>")
                    .append("<a class=\"button secondary\" href=\"").append(context).append("/quiz\">Cancel &amp; Return</a>")
                    .append("</div>")
                    .append("</form></section>");

            if (timerEnabled) {
                html.append("<script>")
                        .append("var timeLeft = ").append(totalSeconds).append(";")
                        .append("var bannerElem = document.getElementById('timerBanner');")
                        .append("var timerElem = document.getElementById('timerDisplay');")
                        .append("var noteElem = document.getElementById('timerNote');")
                        .append("var formElem = document.getElementById('quizForm');")
                        .append("var timerInt = setInterval(function() {")
                        .append("  timeLeft--;")
                        .append("  if (timeLeft <= 0) {")
                        .append("    clearInterval(timerInt);")
                        .append("    timerElem.textContent = '00:00';")
                        .append("    if (noteElem) { noteElem.textContent = 'Time expired — submitting attempt...'; }")
                        .append("    formElem.submit();")
                        .append("    return;")
                        .append("  }")
                        .append("  var m = Math.floor(timeLeft / 60);")
                        .append("  var s = timeLeft % 60;")
                        .append("  timerElem.textContent = (m < 10 ? '0' : '') + m + ':' + (s < 10 ? '0' : '') + s;")
                        .append("  if (timeLeft <= 60 && bannerElem) { bannerElem.classList.add('low'); }")
                        .append("}, 1000);")
                        .append("</script>");
            }

            out.print(WebPages.page(request, "Attempt Quiz: " + quiz.getTitle(), html.toString()));
        } catch (DatabaseException e) {
            out.print(WebPages.page(request, "Error", WebPages.alert("error", e.getMessage())));
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        int userId = (Integer) session.getAttribute("userId");
        String userName = (String) session.getAttribute("userName");
        String context = request.getContextPath();

        int quizId;
        try {
            quizId = Integer.parseInt(request.getParameter("quizId"));
        } catch (NumberFormatException e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid quiz id");
            return;
        }

        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();

        String rawToken = request.getParameter("submissionToken");
        String submittedToken;
        try {
            submittedToken = ResultService.parseValidTokenOrThrow(rawToken);
        } catch (InvalidQuizException tokenError) {
            rejectPost(request, response, out, context, HttpServletResponse.SC_BAD_REQUEST,
                    tokenError.getMessage() + " Please reopen the quiz attempt.");
            return;
        }

        Object sessionTokenObj = session.getAttribute("attemptToken_" + quizId);
        String expectedToken = sessionTokenObj instanceof String token ? token : null;
        if (expectedToken == null) {
            if (resultService.isSubmissionCompleted(userId, quizId, submittedToken)) {
                rejectPost(request, response, out, context, HttpServletResponse.SC_CONFLICT,
                        "Duplicate submission rejected: this quiz attempt has already been submitted.");
            } else {
                rejectPost(request, response, out, context, HttpServletResponse.SC_BAD_REQUEST,
                        "No active attempt session token was found for this quiz. Please start the quiz again.");
            }
            return;
        }
        if (!MessageDigest.isEqual(
                expectedToken.getBytes(StandardCharsets.UTF_8),
                submittedToken.getBytes(StandardCharsets.UTF_8))) {
            rejectPost(request, response, out, context, HttpServletResponse.SC_FORBIDDEN,
                    "Submission rejected: security token does not match the active attempt.");
            return;
        }
        if (resultService.isSubmissionCompleted(userId, quizId, submittedToken)) {
            rejectPost(request, response, out, context, HttpServletResponse.SC_CONFLICT,
                    "Duplicate submission rejected: this quiz attempt has already been submitted.");
            return;
        }

        try {
            Quiz quiz = quizService.getQuizById(quizId);
            if (quiz == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Quiz not found");
                return;
            }
            if (!quiz.isApproved()) {
                rejectPost(request, response, out, context, HttpServletResponse.SC_FORBIDDEN,
                        "Quiz is not approved for participant attempts.");
                return;
            }
            List<Question> questions = quizService.getQuestionsForQuiz(quizId);

            List<Answer> answers = new ArrayList<>();
            for (Question question : questions) {
                String value = request.getParameter("q_" + question.getId());
                long selected = -1;
                if (value != null && !value.isBlank()) {
                    try {
                        selected = Long.parseLong(value);
                    } catch (NumberFormatException parseError) {
                        selected = -1;
                    }
                }
                answers.add(new Answer(question.getId(), selected));
            }

            Object startAttribute = session.getAttribute("attemptStart_" + quizId);
            long elapsedSeconds = 0;
            if (startAttribute instanceof Long start) {
                elapsedSeconds = (System.currentTimeMillis() - start) / 1000;
            }
            boolean timerEnabled = settingsService.isTimerEnabled();
            long allowed = quiz.getDurationMinutes() * 60L;
            boolean timedOut = timerEnabled && elapsedSeconds > allowed;
            if (timedOut) {
                elapsedSeconds = allowed;
            }

            Result result = resultService.submitTokenizedAttempt(quiz, questions, userId, userName,
                    answers, elapsedSeconds, timedOut, submittedToken);

            session.removeAttribute("attemptStart_" + quizId);
            session.removeAttribute("attemptToken_" + quizId);

            renderResult(request, out, context, result, questions, answers);
        } catch (TimeExpiredException | InvalidQuizException | DatabaseException e) {
            out.print(WebPages.page(request, "Submission failed",
                    WebPages.alert("error", e.getMessage())
                            + "<a class=\"button\" href=\"" + context + "/quiz\">Back to quizzes</a>"));
        }
    }

    private void rejectPost(HttpServletRequest request, HttpServletResponse response,
                            PrintWriter out, String context, int statusCode, String message) {
        response.setStatus(statusCode);
        out.print(WebPages.page(request, "Submission rejected",
                WebPages.alert("error", message)
                        + "<a class=\"button\" href=\"" + context + "/quiz\">Back to quizzes</a>"));
    }

    private void renderResult(HttpServletRequest request, PrintWriter out, String context, Result result,
                              List<Question> questions, List<Answer> answers) {
        Map<Integer, Long> chosenByQuestion = new HashMap<>();
        for (Answer answer : answers) {
            chosenByQuestion.put(answer.getQuestionId(), answer.getSelectedOptionId());
        }

        StringBuilder rows = new StringBuilder();
        int number = 1;
        for (Question question : questions) {
            long chosen = chosenByQuestion.getOrDefault(question.getId(), -1L);
            String yourAnswer = "Not Answered";
            boolean correct = false;
            boolean attempted = false;
            for (Option option : question.getOptions()) {
                if (option.getId() == chosen) {
                    yourAnswer = "(" + option.getLetter() + ") " + option.getOptionText();
                    correct = option.isCorrect();
                    attempted = true;
                }
            }
            Option correctOption = question.getCorrectOption();
            String correctAnswer = correctOption == null ? "-"
                    : "(" + correctOption.getLetter() + ") " + correctOption.getOptionText();
            String outcomeBadge = !attempted ? "<span class=\"badge badge-pending\">SKIPPED</span>"
                    : (correct ? "<span class=\"badge badge-approved\">CORRECT</span>" : "<span class=\"badge badge-rejected\">WRONG</span>");

            rows.append("<tr><td>").append(number++).append("</td>")
                    .append("<td>").append(WebPages.escape(question.getText())).append("</td>")
                    .append("<td>").append(WebPages.escape(yourAnswer)).append("</td>")
                    .append("<td>").append(WebPages.escape(correctAnswer)).append("</td>")
                    .append("<td>").append(outcomeBadge).append("</td></tr>");
        }

        boolean passed = result.isPassed();
        String passBadge = passed
                ? "<span class=\"badge badge-pass\">PASSED</span>"
                : "<span class=\"badge badge-fail\">FAILED</span>";
        double pctClamped = Math.max(0.0, Math.min(100.0, result.getPercentage()));

        String body = "<section class=\"card " + (passed ? "card-accent-success" : "card-accent-danger") + "\">"
                + WebPages.sectionHeader("01", "Assessment Result: " + result.getQuizTitle(),
                        "Submitted at " + result.getSubmittedAt(), passBadge)
                + "<div class=\"score-hero-row\">"
                + "  <span class=\"score-pct " + (passed ? "pass" : "fail") + "\">" + String.format("%.1f%%", result.getPercentage()) + "</span>"
                + "  <span class=\"mono\" style=\"font-weight:700;\">" + result.getObtainedMarks() + " / " + result.getTotalMarks() + " Marks</span>"
                + "</div>"
                + "<div class=\"progress-track\"><div class=\"progress-fill " + (passed ? "" : "fail") + "\" style=\"width:" + pctClamped + "%;\"></div></div>"
                + "<div class=\"stats\">"
                + WebPages.statCard("Correct", result.getCorrectAnswers(), "success")
                + WebPages.statCard("Incorrect", result.getIncorrectAnswers(), "danger")
                + WebPages.statCard("Unanswered", Math.max(0, result.getTotalQuestions() - result.getAttemptedQuestions()), "warning")
                + WebPages.statCard("Time Taken", result.getFormattedTimeTaken(), "primary")
                + "</div>"
                + (result.getFeedback() != null && !result.getFeedback().isBlank()
                ? WebPages.alert("success", "Evaluation: " + result.getFeedback()) : "")
                + "<h3 style=\"margin:18px 0 10px;\">Question-by-Question Review</h3>"
                + WebPages.tableWrap("<table><thead><tr><th>#</th><th>Question</th><th>Your Answer</th>"
                        + "<th>Correct Answer</th><th>Outcome</th></tr></thead><tbody>" + rows + "</tbody></table>")
                + "<div class=\"form-actions\">"
                + "  <a class=\"button\" href=\"" + context + "/quiz\">Available Quizzes</a>"
                + "  <a class=\"button secondary\" href=\"" + context + "/result\">View Full History</a>"
                + "</div>"
                + "</section>";
        out.print(WebPages.page(request, "Quiz Result", body));
    }
}