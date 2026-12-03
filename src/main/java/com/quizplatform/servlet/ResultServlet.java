package com.quizplatform.servlet;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.model.Feedback;
import com.quizplatform.model.Result;
import com.quizplatform.service.ResultService;
import com.quizplatform.service.SystemSettingsService;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Scholar Studio performance history & detailed report servlet (/result).
 * Preserves GET /result, GET /result?id=12, direct lookup via getResultById,
 * participant ownership enforcement, and dynamic pass percentage.
 */
@WebServlet(name = "ResultServlet", urlPatterns = {"/result"})
public class ResultServlet extends HttpServlet {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final ResultService resultService = new ResultService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        int userId = (Integer) session.getAttribute("userId");
        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();

        String idParameter = request.getParameter("id");
        if (idParameter != null) {
            try {
                renderDetail(request, response, out, request.getContextPath(), Integer.parseInt(idParameter), userId);
                return;
            } catch (NumberFormatException e) {
                response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid result id");
                return;
            }
        }

        StringBuilder rows = new StringBuilder();
        boolean hasResults = false;
        String errorBlock = "";
        try {
            List<Result> results = resultService.getHistory(userId);
            hasResults = !results.isEmpty();
            for (Result result : results) {
                boolean passed = result.isPassed();
                String pctBadge = passed
                        ? "<span class=\"badge badge-pass mono\">" + String.format("%.1f%%", result.getPercentage()) + "</span>"
                        : "<span class=\"badge badge-fail mono\">" + String.format("%.1f%%", result.getPercentage()) + "</span>";
                String statusBadge = passed
                        ? "<span class=\"badge badge-pass\">PASS</span>"
                        : "<span class=\"badge badge-fail\">FAIL</span>";

                rows.append("<tr>")
                        .append("<td class=\"mono\">#").append(result.getId()).append("</td>")
                        .append("<td><strong>").append(WebPages.escape(result.getQuizTitle())).append("</strong></td>")
                        .append("<td class=\"mono\">").append(result.getSubmittedAt() == null ? "-" : DATE_FORMAT.format(result.getSubmittedAt())).append("</td>")
                        .append("<td class=\"mono\">").append(result.getObtainedMarks()).append(" / ").append(result.getTotalMarks()).append("</td>")
                        .append("<td>").append(pctBadge).append("</td>")
                        .append("<td>").append(statusBadge).append("</td>")
                        .append("<td><a class=\"button secondary small\" href=\"").append(request.getContextPath())
                        .append("/result?id=").append(result.getId()).append("\">View Report</a></td>")
                        .append("</tr>");
            }
        } catch (DatabaseException e) {
            errorBlock = WebPages.alert("error", e.getMessage());
        }

        String tableContent = hasResults
                ? WebPages.tableWrap("<table><thead><tr><th>ID</th><th>Quiz Title</th><th>Submitted</th>"
                        + "<th>Marks</th><th>Score %</th><th>Outcome</th><th>Action</th></tr></thead><tbody>"
                        + rows + "</tbody></table>")
                : WebPages.emptyState("No Attempts Recorded Yet",
                        "Select an approved quiz from the catalog to record your first evaluation.");

        String body = "<section class=\"card card-accent-participant\">"
                + WebPages.sectionHeader("01", "My Attempt History",
                        "Review chronological evaluation scores, pass/fail outcomes, and instructor comments",
                        "<a class=\"button\" href=\"" + request.getContextPath() + "/quiz\">Take a Quiz</a>")
                + errorBlock
                + tableContent
                + "</section>";

        out.print(WebPages.page(request, "My Results", body));
    }

    private void renderDetail(HttpServletRequest request, HttpServletResponse response,
                              PrintWriter out, String context, int resultId, int userId)
            throws IOException {
        try {
            Result result = resultService.getResultById(resultId);
            if (result == null || result.getParticipantId() != userId) {
                response.setStatus(HttpServletResponse.SC_NOT_FOUND);
                out.print(WebPages.page(request, "Not Found",
                        WebPages.alert("error", "The requested assessment result could not be found.")));
                return;
            }

            boolean passed = result.isPassed();
            double threshold = resultService.getPassPercentage();
            double pctClamped = Math.max(0.0, Math.min(100.0, result.getPercentage()));
            String outcomeBadge = passed
                    ? "<span class=\"badge badge-pass\">PASSED</span>"
                    : "<span class=\"badge badge-fail\">FAILED</span>";

            StringBuilder feedbackHtml = new StringBuilder();
            List<Feedback> feedbackList = resultService.getFeedbackForResult(result.getId());
            feedbackHtml.append("<div style=\"margin-top:20px;\">")
                    .append(WebPages.sectionHeader("02", "Instructor Feedback",
                            "Personalized comments from faculty authors or administrators", null));
            if (feedbackList.isEmpty()) {
                feedbackHtml.append(WebPages.emptyState("No Instructor Feedback Yet",
                        "Feedback comments submitted for this evaluation will appear here."));
            } else {
                for (Feedback feedback : feedbackList) {
                    feedbackHtml.append("<div class=\"feedback-note\">")
                            .append("<div class=\"meta\">")
                            .append(WebPages.escape(feedback.getCommentedByName() == null ? "Instructor" : feedback.getCommentedByName()))
                            .append(" &bull; ")
                            .append(feedback.getCreatedAt() == null ? "-" : DATE_FORMAT.format(feedback.getCreatedAt()))
                            .append("</div>")
                            .append("<p>").append(WebPages.escape(feedback.getComment())).append("</p>")
                            .append("</div>");
                }
            }
            feedbackHtml.append("</div>");

            String body = "<section class=\"card " + (passed ? "card-accent-success" : "card-accent-danger") + "\">"
                    + WebPages.sectionHeader("01", "Performance Report: " + result.getQuizTitle(),
                            "Participant: " + result.getParticipantName()
                                    + "  •  Submitted: " + (result.getSubmittedAt() == null ? "-" : DATE_FORMAT.format(result.getSubmittedAt())),
                            outcomeBadge)
                    + "<div class=\"score-hero-row\">"
                    + "  <span class=\"score-pct " + (passed ? "pass" : "fail") + "\">" + String.format("%.1f%%", result.getPercentage()) + "</span>"
                    + "  <span class=\"mono\" style=\"font-weight:700;\">" + result.getObtainedMarks() + " / " + result.getTotalMarks() + " Marks</span>"
                    + "  <span class=\"subtitle\">(Pass threshold: " + SystemSettingsService.formatPercentage(threshold) + "%)</span>"
                    + "</div>"
                    + "<div class=\"progress-track\"><div class=\"progress-fill " + (passed ? "" : "fail") + "\" style=\"width:" + pctClamped + "%;\"></div></div>"
                    + "<div class=\"stats\">"
                    + WebPages.statCard("Correct", result.getCorrectAnswers(), "success")
                    + WebPages.statCard("Incorrect", result.getIncorrectAnswers(), "danger")
                    + WebPages.statCard("Unanswered", Math.max(0, result.getTotalQuestions() - result.getAttemptedQuestions()), "warning")
                    + WebPages.statCard("Time Taken", result.getFormattedTimeTaken(), "primary")
                    + "</div>"
                    + (result.getFeedback() != null && !result.getFeedback().isBlank()
                    ? WebPages.alert("success", result.getFeedback()) : "")
                    + feedbackHtml
                    + "<div class=\"form-actions\">"
                    + "  <a class=\"button secondary\" href=\"" + context + "/result\">Back to History</a>"
                    + "  <a class=\"button\" href=\"" + context + "/quiz\">Available Quizzes</a>"
                    + "</div>"
                    + "</section>";

            out.print(WebPages.page(request, "Assessment Report #" + resultId, body));
        } catch (DatabaseException e) {
            out.print(WebPages.page(request, "Error", WebPages.alert("error", e.getMessage())));
        }
    }
}
