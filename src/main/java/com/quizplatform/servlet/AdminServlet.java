package com.quizplatform.servlet;

import com.quizplatform.dao.AttemptDAO;
import com.quizplatform.dao.QuestionDAO;
import com.quizplatform.dao.impl.AttemptDAOImpl;
import com.quizplatform.dao.impl.QuestionDAOImpl;
import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.exception.InvalidUserException;
import com.quizplatform.model.Admin;
import com.quizplatform.model.Participant;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizCreator;
import com.quizplatform.model.QuizStatus;
import com.quizplatform.model.Result;
import com.quizplatform.model.Role;
import com.quizplatform.model.SystemSetting;
import com.quizplatform.model.User;
import com.quizplatform.service.QuizService;
import com.quizplatform.service.ResultService;
import com.quizplatform.service.SystemSettingsService;
import com.quizplatform.service.UserService;

import javax.servlet.ServletException;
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
 * Administrator web management suite.
 *
 * Implements all functionalities required by the GUVI Specification:
 *  1. User Management (CRUD):
 *     - Input: User details (name, email, password, role)
 *     - Output: Confirmation message for user creation/update/deletion
 *     - Functionality: Manage user accounts and roles.
 *  2. Quiz Content Management:
 *     - Input: Quiz details
 *     - Output: Content approval status
 *     - Functionality: Approve or reject quiz content submitted by quiz creators.
 *  3. System Settings:
 *     - Input: Configuration settings (key, value)
 *     - Output: Confirmation message for successful settings update
 *     - Functionality: Manage system-wide settings.
 *  4. Platform Reports:
 *     - Platform analytics, metrics, and assessment evaluations.
 */
@WebServlet(name = "AdminServlet", urlPatterns = {"/admin"})
public class AdminServlet extends HttpServlet {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final UserService userService = new UserService();
    private final QuizService quizService = new QuizService();
    private final AttemptDAO attemptDAO = new AttemptDAOImpl();
    private final ResultService resultService = new ResultService();
    private final QuestionDAO questionDAO = new QuestionDAOImpl();
    private final SystemSettingsService settingsService = new SystemSettingsService();

    private boolean requireAdmin(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userId") == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return false;
        }
        if (!Role.ADMIN.name().equals(session.getAttribute("role"))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Administrator role required for this page.");
            return false;
        }
        return true;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!requireAdmin(request, response)) {
            return;
        }
        String action = request.getParameter("action");
        if ("logout".equals(action)) {
            request.getSession().invalidate();
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }
        renderDashboard(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        if (!requireAdmin(request, response)) {
            return;
        }
        if (!WebPages.isValidCsrfToken(request)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid or missing security token.");
            return;
        }
        String action = request.getParameter("action");
        String context = request.getContextPath();
        String rawTab = request.getParameter("tab");
        String safeTab = (rawTab == null || rawTab.isBlank()) ? "dashboard" : WebPages.urlEncode(rawTab);

        try {
            if ("approve".equals(action)) {
                int quizId = Integer.parseInt(request.getParameter("quizId"));
                quizService.approveQuiz(quizId, Role.ADMIN);
                response.sendRedirect(context + "/admin?tab=approvals&msg="
                        + WebPages.urlEncode("Quiz #" + quizId + " approved successfully and is now LIVE for students!"));
                return;

            } else if ("reject".equals(action)) {
                int quizId = Integer.parseInt(request.getParameter("quizId"));
                quizService.rejectQuiz(quizId, Role.ADMIN);
                response.sendRedirect(context + "/admin?tab=approvals&msg="
                        + WebPages.urlEncode("Quiz #" + quizId + " rejected. The creator has been notified to revise."));
                return;

            } else if ("add_user".equals(action)) {
                String name = request.getParameter("name");
                String email = request.getParameter("email");
                String password = request.getParameter("password");
                String roleStr = request.getParameter("role");
                Role role = Role.valueOf(roleStr);

                User user;
                if (role == Role.ADMIN) {
                    user = new Admin(0, name, email, password);
                } else if (role == Role.QUIZ_CREATOR) {
                    user = new QuizCreator(0, name, email, password);
                } else {
                    user = new Participant(0, name, email, password);
                }

                userService.createUser(user);
                response.sendRedirect(context + "/admin?tab=users&msg="
                        + WebPages.urlEncode("User '" + name + "' (" + email + ") created successfully with role " + role + "!"));
                return;

            } else if ("change_role".equals(action)) {
                int targetUserId = Integer.parseInt(request.getParameter("userId"));
                int currentAdminId = (Integer) request.getSession().getAttribute("userId");
                String newRoleStr = request.getParameter("role");
                Role newRole = Role.valueOf(newRoleStr);

                User target = userService.getUserById(targetUserId);
                if (target == null) {
                    response.sendRedirect(context + "/admin?tab=users&error="
                            + WebPages.urlEncode("User #" + targetUserId + " was not found."));
                    return;
                }
                User updated;
                if (newRole == Role.ADMIN) {
                    updated = new Admin(target.getId(), target.getName(), target.getEmail(), target.getPassword());
                } else if (newRole == Role.QUIZ_CREATOR) {
                    updated = new QuizCreator(target.getId(), target.getName(), target.getEmail(), target.getPassword());
                } else {
                    updated = new Participant(target.getId(), target.getName(), target.getEmail(), target.getPassword());
                }
                userService.updateUser(updated, currentAdminId, Role.ADMIN);
                response.sendRedirect(context + "/admin?tab=users&msg="
                        + WebPages.urlEncode("Role updated successfully for user #" + targetUserId + " to " + newRole + "!"));
                return;

            } else if ("delete_user".equals(action)) {
                int targetUserId = Integer.parseInt(request.getParameter("userId"));
                int currentAdminId = (Integer) request.getSession().getAttribute("userId");
                userService.deleteUser(targetUserId, currentAdminId, Role.ADMIN);
                response.sendRedirect(context + "/admin?tab=users&msg="
                        + WebPages.urlEncode("User #" + targetUserId + " deleted successfully from system."));
                return;

            } else if ("update_setting".equals(action)) {
                String key = request.getParameter("settingKey");
                String val = request.getParameter("settingValue");
                settingsService.updateSetting(key, val);
                response.sendRedirect(context + "/admin?tab=settings&msg="
                        + WebPages.urlEncode("System setting '" + key + "' updated successfully to '" + val + "'!"));
                return;
            }

            response.sendRedirect(context + "/admin");
        } catch (InvalidUserException | InvalidQuizException e) {
            response.sendRedirect(context + "/admin?tab=" + safeTab
                    + "&error=" + WebPages.urlEncode(e.getMessage()));
        } catch (IllegalArgumentException e) {
            response.sendRedirect(context + "/admin?tab=" + safeTab
                    + "&error=" + WebPages.urlEncode("Invalid request parameter format."));
        } catch (DatabaseException e) {
            response.sendRedirect(context + "/admin?error=" + WebPages.urlEncode("Database error: " + e.getMessage()));
        }
    }

    private void renderDashboard(HttpServletRequest request, HttpServletResponse response)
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

        try {
            List<User> allUsers = userService.getAllUsers();
            List<Quiz> allQuizzes = quizService.getAllQuizzes();
            List<Quiz> pendingQuizzes = quizService.getQuizzesByStatus(QuizStatus.PENDING_APPROVAL.name());
            List<Result> allResults = resultService.getAllResults();
            List<SystemSetting> allSettings = settingsService.getAllSettings();

            int totalUsers = allUsers.size();
            int totalQuizzes = allQuizzes.size();
            int pending = pendingQuizzes.size();
            int approved = (int) allQuizzes.stream().filter(Quiz::isApproved).count();
            int attempts = attemptDAO.countAllAttempts();
            String csrfInput = WebPages.csrfInput(request);

            StringBuilder body = new StringBuilder();

            // Alerts
            if (msg != null && !msg.isBlank()) {
                body.append(WebPages.alert("success", msg));
            }
            if (error != null && !error.isBlank()) {
                body.append(WebPages.alert("error", error));
            }

            // Top Tab Navigation Bar
            body.append("<nav class=\"subnav-tabs\">")
                .append(tabLink(context, "dashboard", "Overview", tab))
                .append(tabLink(context, "users", "User Management (" + totalUsers + ")", tab))
                .append(tabLink(context, "approvals", "Quiz Approvals (" + pending + ")", tab))
                .append(tabLink(context, "settings", "System Settings (" + allSettings.size() + ")", tab))
                .append(tabLink(context, "reports", "Platform Reports", tab))
                .append("</nav>");

            if ("users".equals(tab)) {
                body.append(renderUserManagementTab(context, csrfInput, allUsers));
            } else if ("approvals".equals(tab)) {
                body.append(renderApprovalsTab(context, csrfInput, pendingQuizzes, allQuizzes));
            } else if ("settings".equals(tab)) {
                body.append(renderSettingsTab(context, csrfInput, allSettings));
            } else if ("reports".equals(tab)) {
                body.append(renderReportsTab(context, allUsers, allQuizzes, allResults));
            } else {
                body.append(renderOverviewTab(context, csrfInput, totalUsers, totalQuizzes, pending, approved, attempts, pendingQuizzes));
            }

            out.print(WebPages.page(request, "Admin Console", body.toString()));
        } catch (DatabaseException e) {
            out.print(WebPages.page(request, "Admin Error",
                    WebPages.alert("error", "Database error: " + e.getMessage())));
        }
    }

    private String tabLink(String context, String tabId, String label, String currentTab) {
        boolean active = tabId.equals(currentTab);
        String cls = active ? "subnav-tab active" : "subnav-tab";
        return "<a href=\"" + context + "/admin?tab=" + tabId + "\" class=\"" + cls + "\">" + WebPages.escape(label) + "</a>";
    }

    private String renderOverviewTab(String context, String csrfInput, int users, int quizzes, int pending, int approved,
                                     int attempts, List<Quiz> pendingQuizzes) {
        return "<section class=\"card card-accent-admin\">"
                + WebPages.sectionHeader("01", "Administrator Governance Overview",
                        "Platform telemetry, user governance, and quiz approval controls",
                        "<a class=\"button secondary\" href=\"" + context + "/admin?tab=approvals\">Open Approvals</a>")
                + "<div class=\"stats\">"
                + WebPages.statCard("Total Users", users, "primary")
                + WebPages.statCard("Total Quizzes", quizzes, "")
                + WebPages.statCard("Pending Review", pending, "warning")
                + WebPages.statCard("Approved Live", approved, "success")
                + WebPages.statCard("Total Attempts", attempts, "")
                + "</div>"
                + "</section>"
                + "<section class=\"card\">"
                + WebPages.sectionHeader("02", "Quizzes Awaiting Approval",
                        "Creator submissions requiring administrator verification", null)
                + renderPendingTable(context, csrfInput, pendingQuizzes)
                + "</section>";
    }

    private String renderUserManagementTab(String context, String csrfInput, List<User> allUsers) {
        StringBuilder rows = new StringBuilder();
        for (User u : allUsers) {
            String roleBadge = "badge-participant";
            if (u.getRole() == Role.ADMIN) {
                roleBadge = "badge-admin";
            } else if (u.getRole() == Role.QUIZ_CREATOR) {
                roleBadge = "badge-creator";
            }

            rows.append("<tr>")
                    .append("<td class=\"mono\">#").append(u.getId()).append("</td>")
                    .append("<td><strong>").append(WebPages.escape(u.getName())).append("</strong></td>")
                    .append("<td>").append(WebPages.escape(u.getEmail())).append("</td>")
                    .append("<td><span class=\"badge ").append(roleBadge).append("\">").append(u.getRole()).append("</span></td>")
                    .append("<td><div class=\"cell-actions\">")
                    .append("<form method=\"post\" action=\"").append(context).append("/admin\" class=\"inline\">")
                    .append(csrfInput)
                    .append("<input type=\"hidden\" name=\"action\" value=\"change_role\">")
                    .append("<input type=\"hidden\" name=\"tab\" value=\"users\">")
                    .append("<input type=\"hidden\" name=\"userId\" value=\"").append(u.getId()).append("\">")
                    .append("<select name=\"role\" class=\"compact-select\">")
                    .append("<option value=\"ADMIN\"").append(u.getRole() == Role.ADMIN ? " selected" : "").append(">ADMIN</option>")
                    .append("<option value=\"QUIZ_CREATOR\"").append(u.getRole() == Role.QUIZ_CREATOR ? " selected" : "").append(">QUIZ_CREATOR</option>")
                    .append("<option value=\"PARTICIPANT\"").append(u.getRole() == Role.PARTICIPANT ? " selected" : "").append(">PARTICIPANT</option>")
                    .append("</select>")
                    .append("<button type=\"submit\" class=\"secondary small\">Update</button>")
                    .append("</form>")
                    .append("<form method=\"post\" action=\"").append(context).append("/admin\" class=\"inline\" onsubmit=\"return confirm('Delete user #").append(u.getId()).append(" (").append(WebPages.escape(u.getEmail())).append(")?');\">")
                    .append(csrfInput)
                    .append("<input type=\"hidden\" name=\"action\" value=\"delete_user\">")
                    .append("<input type=\"hidden\" name=\"tab\" value=\"users\">")
                    .append("<input type=\"hidden\" name=\"userId\" value=\"").append(u.getId()).append("\">")
                    .append("<button type=\"submit\" class=\"danger small\">Delete</button>")
                    .append("</form>")
                    .append("</div></td>")
                    .append("</tr>");
        }

        return "<div class=\"grid-2\">"
                + "<section class=\"card card-accent-admin\">"
                + WebPages.sectionHeader("01", "Create New User Account",
                        "Add an administrator, quiz creator, or participant", null)
                + "  <form method=\"post\" action=\"" + context + "/admin\">"
                + csrfInput
                + "    <input type=\"hidden\" name=\"action\" value=\"add_user\">"
                + "    <input type=\"hidden\" name=\"tab\" value=\"users\">"
                + "    <label for=\"name\">Full Name *</label>"
                + "    <input type=\"text\" id=\"name\" name=\"name\" placeholder=\"e.g. Dr. Rajesh Sharma\" required>"
                + "    <label for=\"email\">Email Address *</label>"
                + "    <input type=\"email\" id=\"email\" name=\"email\" placeholder=\"e.g. rajesh@university.edu\" required>"
                + "    <label for=\"password\">Initial Password *</label>"
                + "    <input type=\"password\" id=\"password\" name=\"password\" placeholder=\"Minimum 6 characters\" required>"
                + "    <label for=\"role\">Assigned Role *</label>"
                + "    <select id=\"role\" name=\"role\" required>"
                + "      <option value=\"PARTICIPANT\">Student (PARTICIPANT)</option>"
                + "      <option value=\"QUIZ_CREATOR\">Faculty (QUIZ_CREATOR)</option>"
                + "      <option value=\"ADMIN\">System Administrator (ADMIN)</option>"
                + "    </select>"
                + "    <div class=\"form-actions\">"
                + "      <button type=\"submit\" class=\"full\">Create User Account</button>"
                + "    </div>"
                + "  </form>"
                + "</section>"
                + "<section class=\"card\">"
                + WebPages.sectionHeader("02", "Registered Platform Users (" + allUsers.size() + ")",
                        "Manage user accounts, role assignments, and active admin protections", null)
                + WebPages.tableWrap("<table><thead><tr><th>ID</th><th>Name</th><th>Email</th><th>Role</th><th>Actions</th></tr></thead><tbody>"
                        + rows + "</tbody></table>")
                + "</section>"
                + "</div>";
    }

    private String renderApprovalsTab(String context, String csrfInput, List<Quiz> pendingQuizzes, List<Quiz> allQuizzes) {
        StringBuilder allRows = new StringBuilder();
        for (Quiz q : allQuizzes) {
            String badgeCls = "badge-pending";
            if (q.isApproved()) badgeCls = "badge-approved";
            else if (q.getStatus() == QuizStatus.REJECTED) badgeCls = "badge-rejected";
            else if (q.getStatus() == QuizStatus.DRAFT) badgeCls = "badge-draft";

            allRows.append("<tr>")
                    .append("<td class=\"mono\">#").append(q.getId()).append("</td>")
                    .append("<td><strong>").append(WebPages.escape(q.getTitle())).append("</strong></td>")
                    .append("<td>").append(WebPages.escape(q.getCreatorName())).append("</td>")
                    .append("<td class=\"mono\">").append(q.getDurationMinutes()).append(" min</td>")
                    .append("<td class=\"mono\">").append(q.getTotalMarks()).append(" pts</td>")
                    .append("<td><span class=\"badge ").append(badgeCls).append("\">").append(q.getStatus()).append("</span></td>")
                    .append("</tr>");
        }

        return "<section class=\"card card-accent-admin\">"
                + WebPages.sectionHeader("01", "Quiz Content Approval Queue",
                        "Review quizzes submitted by faculty creators before publishing", null)
                + renderPendingTable(context, csrfInput, pendingQuizzes)
                + "</section>"
                + "<section class=\"card\">"
                + WebPages.sectionHeader("02", "All Platform Quizzes (" + allQuizzes.size() + ")",
                        "Complete registry across Draft, Pending, Approved, and Rejected states", null)
                + (allQuizzes.isEmpty()
                        ? WebPages.emptyState("No Quizzes Registered", "Quizzes created by faculty authors will appear here.")
                        : WebPages.tableWrap("<table><thead><tr><th>ID</th><th>Quiz Title</th><th>Author</th><th>Duration</th><th>Marks</th><th>Status</th></tr></thead><tbody>"
                                + allRows + "</tbody></table>"))
                + "</section>";
    }

    private String renderPendingTable(String context, String csrfInput, List<Quiz> quizzes) {
        if (quizzes.isEmpty()) {
            return WebPages.emptyState("Approval Queue Clear",
                    "All submitted quizzes have been reviewed.");
        }
        StringBuilder rows = new StringBuilder();
        for (Quiz quiz : quizzes) {
            rows.append("<tr>")
                    .append("<td class=\"mono\">#").append(quiz.getId()).append("</td>")
                    .append("<td><strong>").append(WebPages.escape(quiz.getTitle())).append("</strong><br><small style=\"color:var(--text-muted);\">").append(WebPages.escape(quiz.getDescription())).append("</small></td>")
                    .append("<td>").append(WebPages.escape(quiz.getCreatorName())).append("</td>")
                    .append("<td class=\"mono\">").append(quiz.getDurationMinutes()).append(" min</td>")
                    .append("<td class=\"mono\">").append(quiz.getTotalMarks()).append(" pts</td>")
                    .append("<td><span class=\"badge badge-pending\">PENDING</span></td>")
                    .append("<td><div class=\"cell-actions\">")
                    .append("<form method=\"post\" action=\"").append(context).append("/admin\" class=\"inline\">")
                    .append(csrfInput)
                    .append("<input type=\"hidden\" name=\"action\" value=\"approve\">")
                    .append("<input type=\"hidden\" name=\"tab\" value=\"approvals\">")
                    .append("<input type=\"hidden\" name=\"quizId\" value=\"").append(quiz.getId()).append("\">")
                    .append("<button type=\"submit\" class=\"success small\">Approve</button></form>")
                    .append("<form method=\"post\" action=\"").append(context).append("/admin\" class=\"inline\">")
                    .append(csrfInput)
                    .append("<input type=\"hidden\" name=\"action\" value=\"reject\">")
                    .append("<input type=\"hidden\" name=\"tab\" value=\"approvals\">")
                    .append("<input type=\"hidden\" name=\"quizId\" value=\"").append(quiz.getId()).append("\">")
                    .append("<button type=\"submit\" class=\"danger small\">Reject</button></form>")
                    .append("</div></td>")
                    .append("</tr>");
        }
        return WebPages.tableWrap("<table><thead><tr><th>ID</th><th>Quiz Title</th><th>Author</th><th>Duration</th><th>Marks</th><th>Status</th><th>Review Actions</th></tr></thead><tbody>"
                + rows + "</tbody></table>");
    }

    private String renderSettingsTab(String context, String csrfInput, List<SystemSetting> settings) {
        StringBuilder rows = new StringBuilder();
        for (SystemSetting s : settings) {
            rows.append("<tr>")
                    .append("<td class=\"mono\">").append(WebPages.escape(s.getKey())).append("</td>")
                    .append("<td class=\"mono\"><strong>").append(WebPages.escape(s.getValue())).append("</strong></td>")
                    .append("<td>").append(WebPages.escape(s.getDescription())).append("</td>")
                    .append("<td>")
                    .append("<form method=\"post\" action=\"").append(context).append("/admin\" class=\"inline\">")
                    .append(csrfInput)
                    .append("<input type=\"hidden\" name=\"action\" value=\"update_setting\">")
                    .append("<input type=\"hidden\" name=\"tab\" value=\"settings\">")
                    .append("<input type=\"hidden\" name=\"settingKey\" value=\"").append(WebPages.escape(s.getKey())).append("\">")
                    .append("<input type=\"text\" name=\"settingValue\" value=\"").append(WebPages.escape(s.getValue())).append("\" class=\"compact-input\">")
                    .append("<button type=\"submit\" class=\"secondary small\">Save</button>")
                    .append("</form>")
                    .append("</td>")
                    .append("</tr>");
        }

        return "<section class=\"card card-accent-admin\">"
                + WebPages.sectionHeader("01", "Global System Settings",
                        "Manage default quiz durations, pass percentages, timer controls, and branding", null)
                + WebPages.tableWrap("<table><thead><tr><th>Setting Key</th><th>Current Value</th><th>Description</th><th>Action</th></tr></thead><tbody>"
                        + rows + "</tbody></table>")
                + "</section>";
    }

    private String renderReportsTab(String context, List<User> allUsers, List<Quiz> allQuizzes, List<Result> allResults) {
        double passThreshold = settingsService.getPassPercentage();
        int passedCount = (int) allResults.stream().filter(r -> r.isPassed(passThreshold)).count();
        double passRate = allResults.isEmpty() ? 0.0 : (passedCount * 100.0 / allResults.size());

        long adminCount = allUsers.stream().filter(u -> u.getRole() == Role.ADMIN).count();
        long creatorCount = allUsers.stream().filter(u -> u.getRole() == Role.QUIZ_CREATOR).count();
        long studentCount = allUsers.stream().filter(u -> u.getRole() == Role.PARTICIPANT).count();

        StringBuilder resultRows = new StringBuilder();
        int count = 0;
        for (Result r : allResults) {
            if (++count > 15) break;
            resultRows.append("<tr>")
                    .append("<td class=\"mono\">#").append(r.getId()).append("</td>")
                    .append("<td><strong>").append(WebPages.escape(r.getParticipantName())).append("</strong></td>")
                    .append("<td>").append(WebPages.escape(r.getQuizTitle())).append("</td>")
                    .append("<td class=\"mono\">").append(r.getObtainedMarks()).append(" / ").append(r.getTotalMarks()).append("</td>")
                    .append("<td class=\"mono\">").append(String.format("%.1f%%", r.getPercentage())).append("</td>")
                    .append("<td>").append(r.isPassed(passThreshold)
                            ? "<span class=\"badge badge-pass\">PASSED</span>"
                            : "<span class=\"badge badge-fail\">FAILED</span>").append("</td>")
                    .append("<td class=\"mono\">").append(r.getSubmittedAt() == null ? "-" : DATE_FORMAT.format(r.getSubmittedAt())).append("</td>")
                    .append("</tr>");
        }

        return "<section class=\"card card-accent-admin\">"
                + WebPages.sectionHeader("01", "Platform Analytics & Reports",
                        "Cross-platform metrics across user roles, quizzes, and evaluation pass rates", null)
                + "<div class=\"stats\">"
                + WebPages.statCard("Participants", studentCount, "")
                + WebPages.statCard("Creators", creatorCount, "creator")
                + WebPages.statCard("Admins", adminCount, "primary")
                + WebPages.statCard("Total Assessments", allResults.size(), "")
                + WebPages.statCard("Pass Rate", String.format("%.1f%%", passRate), passRate >= passThreshold ? "success" : "warning")
                + "</div>"
                + "</section>"
                + "<section class=\"card\">"
                + WebPages.sectionHeader("02", "Recent Student Assessments",
                        "Latest 15 completed participant evaluations", null)
                + (allResults.isEmpty()
                        ? WebPages.emptyState("No Assessments Taken Yet", "Completed student attempts will appear here automatically.")
                        : WebPages.tableWrap("<table><thead><tr><th>ID</th><th>Student</th><th>Quiz</th><th>Score</th><th>Percentage</th><th>Outcome</th><th>Timestamp</th></tr></thead><tbody>"
                                + resultRows + "</tbody></table>"))
                + "</section>";
    }
}