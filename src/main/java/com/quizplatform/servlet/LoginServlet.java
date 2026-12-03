package com.quizplatform.servlet;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidLoginException;
import com.quizplatform.model.Role;
import com.quizplatform.model.User;
import com.quizplatform.service.AuthenticationService;

import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.io.PrintWriter;

/**
 * Scholar Studio Web Sign-In Servlet (/login).
 * Preserves AuthenticationService validation, session rotation, and role-based routing.
 */
@WebServlet(name = "LoginServlet", urlPatterns = {"/login"})
public class LoginServlet extends HttpServlet {

    private final AuthenticationService authService = new AuthenticationService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        if (session != null && session.getAttribute("userId") != null) {
            String role = (String) session.getAttribute("role");
            String target = "/quiz";
            if (Role.ADMIN.name().equals(role)) {
                target = "/admin";
            } else if (Role.QUIZ_CREATOR.name().equals(role)) {
                target = "/creator";
            }
            response.sendRedirect(request.getContextPath() + target);
            return;
        }
        renderForm(request, response,
                (String) request.getAttribute("error"),
                (String) request.getAttribute("message"));
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String email = request.getParameter("email");
        String password = request.getParameter("password");

        try {
            User user = authService.login(email, password);

            // Prevent session fixation by rotating/recreating the session upon authentication
            HttpSession previous = request.getSession(false);
            if (previous != null) {
                previous.invalidate();
            }
            HttpSession session = request.getSession(true);
            session.setAttribute("userId", user.getId());
            session.setAttribute("userName", user.getName());
            session.setAttribute("userEmail", user.getEmail());
            session.setAttribute("role", user.getRole().name());
            WebPages.getOrCreateCsrfToken(session);

            String target = "/quiz";
            if (user.getRole() == Role.ADMIN) {
                target = "/admin";
            } else if (user.getRole() == Role.QUIZ_CREATOR) {
                target = "/creator";
            }
            response.sendRedirect(request.getContextPath() + target);

        } catch (InvalidLoginException e) {
            request.setAttribute("error", e.getMessage());
            renderForm(request, response, e.getMessage(), null);
        } catch (DatabaseException e) {
            renderForm(request, response, "Database unavailable: " + e.getMessage(), null);
        }
    }

    private void renderForm(HttpServletRequest request, HttpServletResponse response,
                            String error, String message) throws IOException {
        response.setContentType("text/html;charset=UTF-8");
        PrintWriter out = response.getWriter();
        String ctx = request.getContextPath();

        String body = "<div class=\"auth-split\">"
                + "  <aside class=\"auth-brand-col\">"
                + "    <div>"
                + "      <span class=\"eyebrow\" style=\"color:#93C5FD;\">Scholar Studio Edition</span>"
                + "      <h2>QuizPlatform</h2>"
                + "      <p>Academic assessment suite for timed evaluations, automated scoring, and faculty feedback.</p>"
                + "      <div class=\"pillar-list\">"
                + "        <div class=\"pillar-item\"><span class=\"pillar-num\">01</span><div><strong>Timed Assessments</strong><span>Live countdown &amp; auto-submit</span></div></div>"
                + "        <div class=\"pillar-item\"><span class=\"pillar-num\">02</span><div><strong>Authoring Studio</strong><span>A-D banks &amp; approval review</span></div></div>"
                + "        <div class=\"pillar-item\"><span class=\"pillar-num\">03</span><div><strong>Instant Analytics</strong><span>Detailed keys &amp; mentor notes</span></div></div>"
                + "      </div>"
                + "    </div>"
                + "    <p>New students can self-register in the desktop client or sign in with an account created by Admin.</p>"
                + "  </aside>"
                + "  <section class=\"auth-form-col\">"
                + WebPages.sectionHeader("01", "Sign In to Your Account", "Enter your registered email and password", null)
                + (error != null ? WebPages.alert("error", error) : "")
                + (message != null ? WebPages.alert("success", message) : "")
                + "    <form method=\"post\" action=\"" + ctx + "/login\">"
                + "      <label for=\"email\">Email Address</label>"
                + "      <input type=\"email\" id=\"email\" name=\"email\" placeholder=\"e.g. student@quiz.com\" required autofocus>"
                + "      <label for=\"password\">Password</label>"
                + "      <div class=\"input-row-pw\">"
                + "        <input type=\"password\" id=\"password\" name=\"password\" placeholder=\"Enter your password\" required>"
                + "        <button type=\"button\" class=\"toggle-pw-btn\" onclick=\"togglePw(this)\">Show</button>"
                + "      </div>"
                + "      <div class=\"form-actions\">"
                + "        <button type=\"submit\" class=\"full\">Sign In</button>"
                + "        <a class=\"button secondary full\" href=\"" + ctx + "/\">Back to Portal Home</a>"
                + "      </div>"
                + "    </form>"
                + "    <div class=\"demo-box\">"
                + "      <strong>Demo Evaluator Accounts</strong>"
                + "      <div class=\"mono\">Admin: admin@quiz.com / admin123</div>"
                + "      <div class=\"mono\">Creator: creator@quiz.com / creator123</div>"
                + "      <div class=\"mono\">Participant: student@quiz.com / student123</div>"
                + "    </div>"
                + "  </section>"
                + "</div>"
                + "<script>"
                + "function togglePw(btn){var p=document.getElementById('password');if(p.type==='password'){p.type='text';btn.textContent='Hide';}else{p.type='password';btn.textContent='Show';}}"
                + "</script>";
        out.print(WebPages.page(request, "Sign In", body));
    }
}
