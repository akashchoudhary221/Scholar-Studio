package com.quizplatform.servlet;

import com.quizplatform.dao.FeedbackDAO;
import com.quizplatform.dao.impl.FeedbackDAOImpl;
import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.exception.QuizNotFoundException;
import com.quizplatform.model.Feedback;
import com.quizplatform.model.Option;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizStatus;
import com.quizplatform.model.Result;
import com.quizplatform.model.Role;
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
import java.util.ArrayList;
import java.util.List;

/**
 * Quiz Creator Studio web portal.
 *
 * Implements full functionalities required by the GUVI Specification:
 *  1. Create Quizzes:
 *     - Title, Description, Duration, Pass Percentage
 *  2. Question Authoring:
 *     - Add questions with options A, B, C, D, correct answer selector, marks, explanation
 *  3. Content Lifecycle:
 *     - Save drafts, submit for Admin approval, delete drafts
 *  4. Review Student Results:
 *     - View performance and scores of participants taking creator's quizzes
 *  5. Interact with Participants:
 *     - Leave instructor feedback/comments on student attempts
 */
@WebServlet(name = "CreatorServlet", urlPatterns = {"/creator"})
public class CreatorServlet extends HttpServlet {

    private final QuizService quizService = new QuizService();
    private final FeedbackDAO feedbackDAO = new FeedbackDAOImpl();
    private final ResultService resultService = new ResultService();
    private final SystemSettingsService settingsService = new SystemSettingsService();

    private boolean requireCreator(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return false;
        }
        String role = (String) session.getAttribute("role");
        if (!Role.QUIZ_CREATOR.name().equals(role) && !Role.ADMIN.name().equals(role)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Access denied: Quiz Creator role required for this portal.");
            return false;
        }
        return true;
    }

    private int getUserId(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute("userId") != null) {
            return (Integer) session.getAttribute("userId");
        }
        return 0;
    }

    private Role getActorRole(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object raw = session != null ? session.getAttribute("role") : null;
        if (raw instanceof String roleName) {
            try {
                return Role.fromString(roleName);
            } catch (IllegalArgumentException ignored) {
            }
        }
        return null;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!requireCreator(request, response)) {
            return;
        }
        String action = request.getParameter("action");
        if ("logout".equals(action)) {
            request.getSession().invalidate();
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        renderPortal(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!requireCreator(request, response)) {
            return;
        }
        if (!WebPages.isValidCsrfToken(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid or missing security token.");
            return;
        }
        int creatorId = getUserId(request);
        Role actorRole = getActorRole(request);
        String action = request.getParameter("action");
        String context = request.getContextPath();
        String rawTab = request.getParameter("tab");
        String safeTab = (rawTab == null || rawTab.isBlank()) ? "dashboard" : WebPages.urlEncode(rawTab);

        try {
            if ("create_quiz".equals(action)) {
                String title = request.getParameter("title");
                String description = request.getParameter("description");
                int duration = Integer.parseInt(request.getParameter("duration"));

                Quiz quiz = new Quiz(title, description, duration);
                quizService.createQuiz(quiz, creatorId, actorRole);
                response.sendRedirect(context + "/creator?tab=questions&quizId=" + quiz.getId()
                        + "&msg=" + WebPages.urlEncode("Quiz '" + title + "' created successfully! Now add questions below."));
                return;

            } else if ("add_question".equals(action)) {
                int quizId = Integer.parseInt(request.getParameter("quizId"));
                String text = request.getParameter("questionText");
                String optA = request.getParameter("optA");
                String optB = request.getParameter("optB");
                String optC = request.getParameter("optC");
                String optD = request.getParameter("optD");
                String correct = request.getParameter("correctOption"); // "A", "B", "C", "D"
                int marks = Integer.parseInt(request.getParameter("marks"));
                String explanation = request.getParameter("explanation");

                Question question = new Question();
                question.setQuizId(quizId);
                question.setText(text);
                question.setMarks(marks);
                question.setExplanation(explanation);

                List<Option> options = new ArrayList<>();
                options.add(new Option(optA, 1, "A".equalsIgnoreCase(correct)));
                options.add(new Option(optB, 2, "B".equalsIgnoreCase(correct)));
                options.add(new Option(optC, 3, "C".equalsIgnoreCase(correct)));
                options.add(new Option(optD, 4, "D".equalsIgnoreCase(correct)));
                question.setOptions(options);

                quizService.addQuestion(question, creatorId, actorRole);
                response.sendRedirect(context + "/creator?tab=questions&quizId=" + quizId
                        + "&msg=" + WebPages.urlEncode("Question added successfully to quiz!"));
                return;

            } else if ("delete_question".equals(action)) {
                int questionId = Integer.parseInt(request.getParameter("questionId"));
                int quizId = Integer.parseInt(request.getParameter("quizId"));
                quizService.deleteQuestion(questionId, quizId, creatorId, actorRole);
                response.sendRedirect(context + "/creator?tab=questions&quizId=" + quizId
                        + "&msg=" + WebPages.urlEncode("Question deleted successfully."));
                return;

            } else if ("submit_approval".equals(action)) {
                int quizId = Integer.parseInt(request.getParameter("quizId"));
                quizService.submitForApproval(quizId, creatorId, actorRole);
                response.sendRedirect(context + "/creator?tab=myquizzes"
                        + "&msg=" + WebPages.urlEncode("Quiz submitted for Administrator approval!"));
                return;

            } else if ("delete_quiz".equals(action)) {
                int quizId = Integer.parseInt(request.getParameter("quizId"));
                quizService.deleteQuiz(quizId, creatorId, actorRole);
                response.sendRedirect(context + "/creator?tab=myquizzes"
                        + "&msg=" + WebPages.urlEncode("Quiz deleted successfully."));
                return;

            } else if ("add_feedback".equals(action)) {
                int resultId = Integer.parseInt(request.getParameter("resultId"));
                int quizId = Integer.parseInt(request.getParameter("quizId"));
                int participantId = Integer.parseInt(request.getParameter("participantId"));
                String comment = request.getParameter("comment");

                Quiz quiz = quizService.getQuizByIdOrThrow(quizId);
                if (actorRole != Role.ADMIN && quiz.getCreatedBy() != creatorId) {
                    throw new InvalidQuizException("Access denied: you can only leave feedback on your own quizzes.");
                }
                resultService.addFeedback(resultId, quizId, participantId, creatorId, comment);
                response.sendRedirect(context + "/creator?tab=feedback"
                        + "&msg=" + WebPages.urlEncode("Feedback message sent to participant!"));
                return;
            }

            response.sendRedirect(context + "/creator");
        } catch (InvalidQuizException | QuizNotFoundException e) {
            response.sendRedirect(context + "/creator?tab=" + safeTab
                    + "&error=" + WebPages.urlEncode(e.getMessage()));
        } catch (IllegalArgumentException e) {
            response.sendRedirect(context + "/creator?tab=" + safeTab
                    + "&error=" + WebPages.urlEncode("Invalid numeric input provided."));
        } catch (DatabaseException e) {
            response.sendRedirect(context + "/creator?error=" + WebPages.urlEncode("Database error: " + e.getMessage()));
        }
    }

    private void renderPortal(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();
        String context = request.getContextPath();
        String tab = request.getParameter("tab");
        if (tab == null || tab.isBlank()) {
            tab = "dashboard";
        }
        String msg = request.getParameter("msg");
        String error = request.getParameter("error");
        int creatorId = getUserId(request);
        Role actorRole = getActorRole(request);

        try {
            List<Quiz> myQuizzes = quizService.getQuizzesByCreator(creatorId);
            List<Result> studentResults = resultService.getResultsForCreator(creatorId);

            int totalDrafts = (int) myQuizzes.stream().filter(q -> q.getStatus() == QuizStatus.DRAFT).count();
            int totalPending = (int) myQuizzes.stream().filter(q -> q.getStatus() == QuizStatus.PENDING_APPROVAL).count();
            int totalApproved = (int) myQuizzes.stream().filter(Quiz::isApproved).count();
            String csrfInput = WebPages.csrfInput(request);

            StringBuilder body = new StringBuilder();

            // Alerts
            if (msg != null && !msg.isBlank()) {
                body.append(WebPages.alert("success", msg));
            }
            if (error != null && !error.isBlank()) {
                body.append(WebPages.alert("error", error));
            }

            // Top Studio Navigation Tabs
            body.append("<nav class=\"subnav-tabs\">")
                .append(tabLink(context, "dashboard", "Studio Overview", tab))
                .append(tabLink(context, "create", "Create Quiz", tab))
                .append(tabLink(context, "myquizzes", "My Quizzes (" + myQuizzes.size() + ")", tab))
                .append(tabLink(context, "questions", "Author Questions", tab))
                .append(tabLink(context, "results", "Student Results (" + studentResults.size() + ")", tab))
                .append(tabLink(context, "feedback", "Participant Feedback", tab))
                .append("</nav>");

            if ("create".equals(tab)) {
                body.append(renderCreateQuizTab(context, csrfInput));
            } else if ("questions".equals(tab)) {
                body.append(renderAuthorQuestionsTab(context, csrfInput, request, myQuizzes, creatorId, actorRole));
            } else if ("myquizzes".equals(tab)) {
                body.append(renderMyQuizzesTab(context, csrfInput, myQuizzes, actorRole));
            } else if ("results".equals(tab)) {
                body.append(renderStudentResultsTab(context, studentResults));
            } else if ("feedback".equals(tab)) {
                body.append(renderFeedbackTab(context, csrfInput, myQuizzes, studentResults));
            } else {
                body.append(renderDashboardOverview(context, myQuizzes, studentResults, totalDrafts, totalPending, totalApproved));
            }

            out.print(WebPages.page(request, "Quiz Creator Studio", body.toString()));
        } catch (DatabaseException e) {
            out.print(WebPages.page(request, "Creator Studio Error",
                    WebPages.alert("error", "Database error: " + e.getMessage())));
        }
    }

    private String tabLink(String context, String tabId, String label, String currentTab) {
        boolean active = tabId.equals(currentTab);
        String cls = active ? "subnav-tab creator active" : "subnav-tab creator";
        return "<a href=\"" + context + "/creator?tab=" + tabId + "\" class=\"" + cls + "\">" + WebPages.escape(label) + "</a>";
    }

    private String renderDashboardOverview(String context, List<Quiz> myQuizzes, List<Result> studentResults,
                                           int drafts, int pending, int approved) {
        return "<section class=\"card card-accent-creator\">"
                + WebPages.sectionHeader("01", "Faculty Authoring Studio",
                        "Manage your quiz catalog, author A-D questions, and review student evaluations",
                        "<a class=\"button teal\" href=\"" + context + "/creator?tab=create\">Create New Quiz</a>")
                + "<div class=\"stats\">"
                + WebPages.statCard("Authored Quizzes", myQuizzes.size(), "creator")
                + WebPages.statCard("Drafts", drafts, "")
                + WebPages.statCard("Pending Review", pending, "warning")
                + WebPages.statCard("Approved Live", approved, "success")
                + WebPages.statCard("Student Attempts", studentResults.size(), "")
                + "</div>"
                + "</section>"
                + "<div class=\"grid-2\">"
                + "  <section class=\"card\">"
                + WebPages.sectionHeader("02", "Quick Studio Actions", "Jump directly into authoring workflows", null)
                + "    <div class=\"form-actions\" style=\"flex-direction:column;\">"
                + "      <a class=\"button teal full\" href=\"" + context + "/creator?tab=create\">Create a New Quiz Draft</a>"
                + "      <a class=\"button secondary full\" href=\"" + context + "/creator?tab=questions\">Author Questions (Options A-D)</a>"
                + "      <a class=\"button secondary full\" href=\"" + context + "/creator?tab=myquizzes\">Submit Quizzes for Approval</a>"
                + "      <a class=\"button secondary full\" href=\"" + context + "/creator?tab=results\">Inspect Student Performance</a>"
                + "    </div>"
                + "  </section>"
                + "  <section class=\"card elevated\">"
                + WebPages.sectionHeader("03", "Authoring Lifecycle", "Editing rules and approval steps", null)
                + "    <div style=\"display:flex; flex-direction:column; gap:10px;\">"
                + "      <div class=\"workflow-step\"><h4>Draft &amp; Question Authoring</h4><p>New quizzes begin as Drafts so you can add A-D options, marks, and review explanations.</p></div>"
                + "      <div class=\"workflow-step amber\"><h4>Approval Submission</h4><p>Quizzes require at least 1 question before submission; edits lock while Pending or Approved.</p></div>"
                + "      <div class=\"workflow-step green\"><h4>Evaluation &amp; Feedback</h4><p>Once live, review participant scorecards and leave targeted feedback comments.</p></div>"
                + "    </div>"
                + "  </section>"
                + "</div>";
    }

    private String renderCreateQuizTab(String context, String csrfInput) {
        int defaultDuration = settingsService.getDefaultDurationMinutesOrDefault();
        String passMarkLabel = SystemSettingsService.formatPercentage(settingsService.getPassPercentage()) + "%";
        return "<section class=\"card card-accent-creator\" style=\"max-width: 720px; margin: 0 auto;\">"
                + WebPages.sectionHeader("01", "Create New Quiz",
                        "Define title, description, and assessment duration", null)
                + "<form method=\"post\" action=\"" + context + "/creator\">"
                + csrfInput
                + "  <input type=\"hidden\" name=\"action\" value=\"create_quiz\">"
                + "  <label for=\"title\">Quiz Title *</label>"
                + "  <input type=\"text\" id=\"title\" name=\"title\" placeholder=\"e.g. Java Collections &amp; Generics\" required>"
                + "  <label for=\"description\">Description / Topic Scope *</label>"
                + "  <textarea id=\"description\" name=\"description\" rows=\"3\" placeholder=\"Covers List, Set, Map, equals/hashCode, type erasure, and wildcards.\" required></textarea>"
                + "  <div class=\"form-grid-2\">"
                + "    <div>"
                + "      <label for=\"duration\">Duration (Minutes) *</label>"
                + "      <input type=\"number\" id=\"duration\" name=\"duration\" min=\"1\" max=\"480\" value=\"" + defaultDuration + "\" required>"
                + "    </div>"
                + "    <div>"
                + "      <label>Global Pass Percentage</label>"
                + "      <input type=\"text\" value=\"" + WebPages.escape(passMarkLabel) + " (Admin Setting)\" disabled>"
                + "    </div>"
                + "  </div>"
                + "  <div class=\"form-actions\">"
                + "    <button type=\"submit\" class=\"teal\">Save Draft &amp; Add Questions</button>"
                + "    <a class=\"button secondary\" href=\"" + context + "/creator?tab=myquizzes\">Cancel</a>"
                + "  </div>"
                + "</form>"
                + "</section>";
    }

    private String renderAuthorQuestionsTab(String context, String csrfInput, HttpServletRequest request, List<Quiz> myQuizzes,
                                            int actorId, Role actorRole)
            throws DatabaseException {
        if (myQuizzes.isEmpty()) {
            return "<section class=\"card\"><div class=\"alert warning\"><span>🔔</span><span>You must create a quiz first before authoring questions. <a href=\"" + context + "/creator?tab=create\" style=\"font-weight:600;\">Create Quiz Now</a></span></div></section>";
        }

        String quizIdParam = request.getParameter("quizId");
        Quiz selectedQuiz = myQuizzes.get(0);
        int selectedQuizId = selectedQuiz.getId();
        boolean unauthorizedSelection = false;
        if (quizIdParam != null && !quizIdParam.isBlank()) {
            try {
                int requestedId = Integer.parseInt(quizIdParam);
                Quiz match = myQuizzes.stream().filter(q -> q.getId() == requestedId).findFirst().orElse(null);
                if (match != null || actorRole == Role.ADMIN) {
                    selectedQuizId = requestedId;
                    if (match != null) {
                        selectedQuiz = match;
                    }
                } else {
                    unauthorizedSelection = true;
                }
            } catch (Exception ignored) {
            }
        }
        boolean canEditSelected = actorRole == Role.ADMIN
                || selectedQuiz.getStatus() == QuizStatus.DRAFT
                || selectedQuiz.getStatus() == QuizStatus.REJECTED;

        StringBuilder quizOptions = new StringBuilder();
        for (Quiz q : myQuizzes) {
            boolean sel = q.getId() == selectedQuizId;
            quizOptions.append("<option value=\"").append(q.getId()).append("\"")
                    .append(sel ? " selected" : "")
                    .append(">")
                    .append(WebPages.escape(q.getTitle()))
                    .append(" (").append(q.getStatus()).append(")")
                    .append("</option>");
        }

        List<Question> questions;
        try {
            questions = quizService.getQuestionsForAuthoring(selectedQuizId, actorId, actorRole);
        } catch (InvalidQuizException | QuizNotFoundException e) {
            return "<section class=\"card\">" + WebPages.alert("error", e.getMessage()) + "</section>";
        }

        StringBuilder questionRows = new StringBuilder();
        int idx = 1;
        for (Question q : questions) {
            questionRows.append("<tr>")
                    .append("<td>#").append(idx++).append("</td>")
                    .append("<td><b>").append(WebPages.escape(q.getText())).append("</b></td>")
                    .append("<td>").append(q.getMarks()).append(" pts</td>")
                    .append("<td>");
            if (canEditSelected) {
                questionRows.append("<form method=\"post\" action=\"").append(context).append("/creator\" class=\"inline\">")
                        .append(csrfInput)
                        .append("<input type=\"hidden\" name=\"action\" value=\"delete_question\">")
                        .append("<input type=\"hidden\" name=\"tab\" value=\"questions\">")
                        .append("<input type=\"hidden\" name=\"questionId\" value=\"").append(q.getId()).append("\">")
                        .append("<input type=\"hidden\" name=\"quizId\" value=\"").append(selectedQuizId).append("\">")
                        .append("<button type=\"submit\" class=\"danger small\">Delete</button>")
                        .append("</form>");
            } else {
                questionRows.append("<span class=\"badge badge-draft\">Locked</span>");
            }
            questionRows.append("</td>")
                    .append("</tr>");
        }
        if (questions.isEmpty()) {
            questionRows.append("<tr><td colspan=\"4\" style=\"text-align:center; color:var(--text-muted);\">No questions added to this quiz yet. Use the authoring form below.</td></tr>");
        }

        return (unauthorizedSelection
                ? WebPages.alert("error", "Access denied: you can only author questions for your own quizzes.")
                : "")
                + (!canEditSelected
                ? WebPages.alert("warning", "Quiz is currently " + selectedQuiz.getStatus().getLabel() + "; editing questions is locked until rejected or returned to Draft.")
                : "")
                + "<div class=\"grid-2\">"
                + "<section class=\"card card-accent-creator\">"
                + WebPages.sectionHeader("01", "Question Authoring (Options A-D)",
                        "Add questions with 4 choices, marks, and explanation", null)
                + "  <form method=\"post\" action=\"" + context + "/creator\">"
                + csrfInput
                + "    <input type=\"hidden\" name=\"action\" value=\"add_question\">"
                + "    <input type=\"hidden\" name=\"tab\" value=\"questions\">"
                + "    <label for=\"quizSelect\">Target Quiz</label>"
                + "    <select id=\"quizSelect\" name=\"quizId\" onchange=\"location.href='" + context + "/creator?tab=questions&quizId=' + this.value;\">"
                + quizOptions
                + "    </select>"
                + "    <label for=\"questionText\">Question Text *</label>"
                + "    <textarea id=\"questionText\" name=\"questionText\" rows=\"3\" placeholder=\"e.g. Which collection preserves insertion order and allows duplicates?\" required></textarea>"
                + "    <div class=\"form-grid-2\">"
                + "      <div>"
                + "        <label for=\"optA\">Option A *</label>"
                + "        <input type=\"text\" id=\"optA\" name=\"optA\" placeholder=\"Choice A\" required>"
                + "      </div>"
                + "      <div>"
                + "        <label for=\"optB\">Option B *</label>"
                + "        <input type=\"text\" id=\"optB\" name=\"optB\" placeholder=\"Choice B\" required>"
                + "      </div>"
                + "      <div>"
                + "        <label for=\"optC\">Option C *</label>"
                + "        <input type=\"text\" id=\"optC\" name=\"optC\" placeholder=\"Choice C\" required>"
                + "      </div>"
                + "      <div>"
                + "        <label for=\"optD\">Option D *</label>"
                + "        <input type=\"text\" id=\"optD\" name=\"optD\" placeholder=\"Choice D\" required>"
                + "      </div>"
                + "    </div>"
                + "    <div class=\"form-grid-2\">"
                + "      <div>"
                + "        <label for=\"correctOption\">Correct Answer *</label>"
                + "        <select id=\"correctOption\" name=\"correctOption\" required>"
                + "          <option value=\"A\">Option A</option>"
                + "          <option value=\"B\">Option B</option>"
                + "          <option value=\"C\">Option C</option>"
                + "          <option value=\"D\">Option D</option>"
                + "        </select>"
                + "      </div>"
                + "      <div>"
                + "        <label for=\"marks\">Marks *</label>"
                + "        <input type=\"number\" id=\"marks\" name=\"marks\" min=\"1\" max=\"20\" value=\"1\" required>"
                + "      </div>"
                + "    </div>"
                + "    <label for=\"explanation\">Feedback / Explanation</label>"
                + "    <input type=\"text\" id=\"explanation\" name=\"explanation\" placeholder=\"Shown to participants during result review\">"
                + "    <div class=\"form-actions\">"
                + "      <button type=\"submit\" class=\"teal full\"" + (canEditSelected ? "" : " disabled") + ">Add Question to Quiz</button>"
                + "    </div>"
                + "  </form>"
                + "</section>"
                + "<section class=\"card\">"
                + WebPages.sectionHeader("02", "Questions in Selected Quiz (" + questions.size() + ")",
                        "Review or remove authored questions", null)
                + (questions.isEmpty()
                        ? WebPages.emptyState("No Questions Added", "Use the authoring form on the left to add questions.")
                        : WebPages.tableWrap("<table><thead><tr><th>#</th><th>Question</th><th>Marks</th><th>Action</th></tr></thead><tbody>"
                                + questionRows + "</tbody></table>"))
                + "</section>"
                + "</div>";
    }

    private String renderMyQuizzesTab(String context, String csrfInput, List<Quiz> myQuizzes, Role actorRole) {
        StringBuilder rows = new StringBuilder();
        for (Quiz q : myQuizzes) {
            String badgeClass = "badge-pending";
            if (q.isApproved()) {
                badgeClass = "badge-approved";
            } else if (q.getStatus() == QuizStatus.REJECTED) {
                badgeClass = "badge-rejected";
            } else if (q.getStatus() == QuizStatus.DRAFT) {
                badgeClass = "badge-draft";
            }

            boolean editable = q.getStatus() == QuizStatus.DRAFT || q.getStatus() == QuizStatus.REJECTED;
            rows.append("<tr>")
                    .append("<td class=\"mono\">#").append(q.getId()).append("</td>")
                    .append("<td><strong>").append(WebPages.escape(q.getTitle())).append("</strong><br><small style=\"color:var(--text-muted);\">").append(WebPages.escape(q.getDescription())).append("</small></td>")
                    .append("<td class=\"mono\">").append(q.getDurationMinutes()).append(" min</td>")
                    .append("<td class=\"mono\">").append(q.getTotalMarks()).append(" pts</td>")
                    .append("<td><span class=\"badge ").append(badgeClass).append("\">").append(q.getStatus()).append("</span></td>")
                    .append("<td><div class=\"cell-actions\">")
                    .append("<a class=\"button secondary small\" href=\"").append(context).append("/creator?tab=questions&quizId=").append(q.getId()).append("\">Questions</a>");

            if (editable) {
                rows.append("<form method=\"post\" action=\"").append(context).append("/creator\" class=\"inline\">")
                        .append(csrfInput)
                        .append("<input type=\"hidden\" name=\"action\" value=\"submit_approval\">")
                        .append("<input type=\"hidden\" name=\"tab\" value=\"myquizzes\">")
                        .append("<input type=\"hidden\" name=\"quizId\" value=\"").append(q.getId()).append("\">")
                        .append("<button type=\"submit\" class=\"success small\">Submit</button></form>");
            }

            if (editable || actorRole == Role.ADMIN) {
                rows.append("<form method=\"post\" action=\"").append(context).append("/creator\" class=\"inline\" onsubmit=\"return confirm('Delete this quiz?');\">")
                        .append(csrfInput)
                        .append("<input type=\"hidden\" name=\"action\" value=\"delete_quiz\">")
                        .append("<input type=\"hidden\" name=\"tab\" value=\"myquizzes\">")
                        .append("<input type=\"hidden\" name=\"quizId\" value=\"").append(q.getId()).append("\">")
                        .append("<button type=\"submit\" class=\"danger small\">Delete</button></form>");
            }
            rows.append("</div></td>")
                    .append("</tr>");
        }

        return "<section class=\"card card-accent-creator\">"
                + WebPages.sectionHeader("01", "My Authored Quizzes",
                        "Track authoring progress, status badges, and approval workflows",
                        "<a class=\"button teal\" href=\"" + context + "/creator?tab=create\">Create New Quiz</a>")
                + (myQuizzes.isEmpty()
                        ? WebPages.emptyState("No Quizzes Created Yet", "Click 'Create New Quiz' to start authoring your first quiz.")
                        : WebPages.tableWrap("<table><thead><tr><th>ID</th><th>Quiz Details</th><th>Duration</th><th>Marks</th><th>Status</th><th>Actions</th></tr></thead><tbody>"
                                + rows + "</tbody></table>"))
                + "</section>";
    }

    private String renderStudentResultsTab(String context, List<Result> studentResults) {
        StringBuilder rows = new StringBuilder();
        for (Result r : studentResults) {
            String statusBadge = r.isPassed()
                    ? "<span class=\"badge badge-pass\">PASSED</span>"
                    : "<span class=\"badge badge-fail\">FAILED</span>";

            rows.append("<tr>")
                    .append("<td class=\"mono\">#").append(r.getId()).append("</td>")
                    .append("<td><strong>").append(WebPages.escape(r.getParticipantName())).append("</strong></td>")
                    .append("<td>").append(WebPages.escape(r.getQuizTitle())).append("</td>")
                    .append("<td class=\"mono\">").append(r.getObtainedMarks()).append(" / ").append(r.getTotalMarks()).append("</td>")
                    .append("<td class=\"mono\">").append(String.format("%.1f%%", r.getPercentage())).append("</td>")
                    .append("<td>").append(statusBadge).append("</td>")
                    .append("<td>")
                    .append("<a class=\"button secondary small\" href=\"").append(context).append("/creator?tab=feedback&resultId=").append(r.getId()).append("&quizId=").append(r.getQuizId()).append("&participantId=").append(r.getParticipantId()).append("\">Give Feedback</a>")
                    .append("</td>")
                    .append("</tr>");
        }

        return "<section class=\"card card-accent-creator\">"
                + WebPages.sectionHeader("01", "Student Quiz Results",
                        "Inspect participant scores, percentage outcomes, and leave personalized feedback", null)
                + (studentResults.isEmpty()
                        ? WebPages.emptyState("No Student Attempts Recorded", "Participant attempts on your approved quizzes will appear here.")
                        : WebPages.tableWrap("<table><thead><tr><th>ID</th><th>Student</th><th>Quiz Title</th><th>Score</th><th>Percentage</th><th>Status</th><th>Action</th></tr></thead><tbody>"
                                + rows + "</tbody></table>"))
                + "</section>";
    }

    private String renderFeedbackTab(String context, String csrfInput, List<Quiz> myQuizzes, List<Result> studentResults)
            throws DatabaseException {
        StringBuilder feedbackRows = new StringBuilder();
        List<Feedback> allFeedbacks = new ArrayList<>();
        for (Quiz q : myQuizzes) {
            allFeedbacks.addAll(feedbackDAO.getFeedbackByQuiz(q.getId()));
        }

        for (Feedback f : allFeedbacks) {
            feedbackRows.append("<tr>")
                    .append("<td class=\"mono\">#").append(f.getId()).append("</td>")
                    .append("<td><strong>").append(WebPages.escape(f.getParticipantName())).append("</strong></td>")
                    .append("<td>").append(WebPages.escape(f.getQuizTitle())).append("</td>")
                    .append("<td>").append(WebPages.escape(f.getComment())).append("</td>")
                    .append("<td class=\"mono\">").append(f.getCreatedAt() == null ? "-" : f.getCreatedAt()).append("</td>")
                    .append("</tr>");
        }

        StringBuilder resultOptions = new StringBuilder();
        for (Result r : studentResults) {
            resultOptions.append("<option value=\"").append(r.getId()).append("\"")
                    .append(" data-quiz=\"").append(r.getQuizId()).append("\"")
                    .append(" data-part=\"").append(r.getParticipantId()).append("\">")
                    .append(WebPages.escape(r.getParticipantName())).append(" &mdash; ")
                    .append(WebPages.escape(r.getQuizTitle())).append(" (")
                    .append(String.format("%.1f%%", r.getPercentage())).append(")")
                    .append("</option>");
        }

        return "<div class=\"grid-2\">"
                + "<section class=\"card card-accent-creator\">"
                + WebPages.sectionHeader("01", "Interact with Participants",
                        "Send guidance and review comments to students", null)
                + (studentResults.isEmpty()
                    ? WebPages.emptyState("No Attempts Available", "Participant attempts are required before sending feedback.")
                    : "<form method=\"post\" action=\"" + context + "/creator\">"
                    + csrfInput
                    + "  <input type=\"hidden\" name=\"action\" value=\"add_feedback\">"
                    + "  <input type=\"hidden\" name=\"tab\" value=\"feedback\">"
                    + "  <label for=\"resultSelect\">Select Student Assessment</label>"
                    + "  <select id=\"resultSelect\" name=\"resultId\" onchange=\"updateHiddenFields(this);\" required>"
                    + resultOptions
                    + "  </select>"
                    + "  <input type=\"hidden\" id=\"quizIdHidden\" name=\"quizId\" value=\"" + studentResults.get(0).getQuizId() + "\">"
                    + "  <input type=\"hidden\" id=\"partIdHidden\" name=\"participantId\" value=\"" + studentResults.get(0).getParticipantId() + "\">"
                    + "  <label for=\"comment\">Feedback Message *</label>"
                    + "  <textarea id=\"comment\" name=\"comment\" rows=\"3\" placeholder=\"e.g. Strong accuracy on OOP questions; review concurrency patterns.\" required></textarea>"
                    + "  <div class=\"form-actions\">"
                    + "    <button type=\"submit\" class=\"teal full\">Send Feedback to Student</button>"
                    + "  </div>"
                    + "</form>"
                    + "<script>"
                    + "function updateHiddenFields(sel) {"
                    + "  var opt = sel.options[sel.selectedIndex];"
                    + "  document.getElementById('quizIdHidden').value = opt.getAttribute('data-quiz');"
                    + "  document.getElementById('partIdHidden').value = opt.getAttribute('data-part');"
                    + "}"
                    + "</script>")
                + "</section>"
                + "<section class=\"card\">"
                + WebPages.sectionHeader("02", "Sent Feedback History (" + allFeedbacks.size() + ")",
                        "Feedback visible inside student performance reports", null)
                + (allFeedbacks.isEmpty()
                        ? WebPages.emptyState("No Feedback Sent Yet", "Use the form on the left to send guidance to students.")
                        : WebPages.tableWrap("<table><thead><tr><th>ID</th><th>Student</th><th>Quiz</th><th>Message</th><th>Date</th></tr></thead><tbody>"
                                + feedbackRows + "</tbody></table>"))
                + "</section>"
                + "</div>";
    }
}
