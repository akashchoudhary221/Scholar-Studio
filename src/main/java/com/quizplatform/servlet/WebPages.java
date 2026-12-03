package com.quizplatform.servlet;

import com.quizplatform.model.Role;
import com.quizplatform.service.SystemSettingsService;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

/**
 * Scholar Studio 2.0 server-side HTML template renderer for the Java Servlet module.
 * Provides a full 244px Deep Scholar Navy sidebar + 64px top workspace bar for
 * authenticated sessions (Admin, Quiz Creator, Participant), clean top header for
 * public/auth routes, interactive radio-card / jump-pill enhancement on quiz attempts,
 * and strict XSS + CSRF protection.
 */
public final class WebPages {

    public static final String CSRF_SESSION_KEY = "csrfToken";
    public static final String CSRF_PARAM = "csrfToken";

    private static final String BRAND_SVG = "<svg width=\"18\" height=\"18\" viewBox=\"0 0 24 24\" fill=\"none\" "
            + "stroke=\"currentColor\" stroke-width=\"2.1\" stroke-linecap=\"round\" stroke-linejoin=\"round\">"
            + "<path d=\"M22 10v6M2 10l10-5 10 5-10 5z\"/>"
            + "<path d=\"M6 12v5c3 3 9 3 12 0v-5\"/>"
            + "</svg>";

    private WebPages() {
    }

    /**
     * Session-aware page renderer adapting navigation & role workspace styling
     * strictly to Admin, Quiz Creator, or Participant sessions.
     */
    public static String page(HttpServletRequest request, String title, String body) {
        String contextPath = request != null && request.getContextPath() != null ? request.getContextPath() : "";
        HttpSession session = request != null ? request.getSession(false) : null;
        String role = session != null ? (String) session.getAttribute("role") : null;
        String userName = session != null ? (String) session.getAttribute("userName") : null;
        String platformName = new SystemSettingsService().getPlatformName();

        boolean isAdmin = Role.ADMIN.name().equals(role);
        boolean isCreator = Role.QUIZ_CREATOR.name().equals(role);
        boolean isParticipant = Role.PARTICIPANT.name().equals(role);

        if (isAdmin || isCreator || isParticipant) {
            return renderAuthenticatedShell(
                    request, contextPath, platformName, title, body, role, userName);
        }
        return renderPublicShell(contextPath, platformName, title, body);
    }

    /** Overloaded helper when HttpServletRequest is not directly passed. */
    public static String page(String contextPath, String title, String body) {
        String safeCtx = contextPath != null ? contextPath : "";
        String platformName = new SystemSettingsService().getPlatformName();
        return renderPublicShell(safeCtx, platformName, title, body);
    }

    private static String renderPublicShell(String contextPath, String platformName, String title, String body) {
        return "<!DOCTYPE html>\n"
                + "<html lang=\"en\">\n"
                + "<head>\n"
                + "  <meta charset=\"UTF-8\">\n"
                + "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n"
                + "  <title>" + escape(title) + " | " + escape(platformName) + "</title>\n"
                + "  <link rel=\"stylesheet\" href=\"" + contextPath + "/css/style.css\">\n"
                + "</head>\n"
                + "<body>\n"
                + "  <header class=\"public-header\">\n"
                + "    <div class=\"header-container\">\n"
                + "      <a href=\"" + contextPath + "/\" class=\"brand\">\n"
                + "        <span class=\"brand-mark\" aria-hidden=\"true\">" + BRAND_SVG + "</span>\n"
                + "        <span class=\"brand-title\">Scholar Studio</span>\n"
                + "        <span class=\"brand-badge\">QuizPlatform 2.0</span>\n"
                + "      </a>\n"
                + "      <nav>\n"
                + "        <a href=\"" + contextPath + "/\">Home</a>\n"
                + "        <a href=\"" + contextPath + "/architecture.html\">Architecture</a>\n"
                + "        <a href=\"" + contextPath + "/login\">Sign In</a>\n"
                + "        <a href=\"" + contextPath + "/quiz\" class=\"nav-cta\">Get Started</a>\n"
                + "      </nav>\n"
                + "    </div>\n"
                + "  </header>\n"
                + "  <main>\n"
                + body + "\n"
                + "  </main>\n"
                + "  <footer>\n"
                + "    <p>" + escape(platformName) + " &bull; Scholar Studio 2.0 &bull; Java 17, Servlets, JDBC &amp; MySQL 8</p>\n"
                + "  </footer>\n"
                + enhancementScript()
                + "</body>\n"
                + "</html>\n";
    }

    private static String renderAuthenticatedShell(HttpServletRequest request, String contextPath,
                                                   String platformName, String title, String body,
                                                   String role, String userName) {
        String uri = request != null && request.getRequestURI() != null ? request.getRequestURI() : "";
        String tab = request != null ? request.getParameter("tab") : null;
        if (tab == null || tab.isBlank()) {
            tab = "dashboard";
        }

        String roleClass;
        String roleContextLabel;
        String roleBadgeText;
        String badgeClass;
        String brandHref;
        String logoutHref;
        StringBuilder sidebarLinks = new StringBuilder();

        if (Role.ADMIN.name().equals(role)) {
            roleClass = "role-admin";
            roleContextLabel = "Admin Governance Suite";
            roleBadgeText = "Administrator";
            badgeClass = "badge-admin";
            brandHref = contextPath + "/admin";
            logoutHref = contextPath + "/admin?action=logout";
            sidebarLinks.append(sidebarLink(contextPath + "/admin?tab=dashboard", "Overview", "dashboard".equals(tab)))
                        .append(sidebarLink(contextPath + "/admin?tab=users", "User Management", "users".equals(tab)))
                        .append(sidebarLink(contextPath + "/admin?tab=approvals", "Quiz Approvals", "approvals".equals(tab)))
                        .append(sidebarLink(contextPath + "/admin?tab=settings", "System Settings", "settings".equals(tab)))
                        .append(sidebarLink(contextPath + "/admin?tab=reports", "Platform Reports", "reports".equals(tab)));
        } else if (Role.QUIZ_CREATOR.name().equals(role)) {
            roleClass = "role-creator";
            roleContextLabel = "Faculty Authoring Studio";
            roleBadgeText = "Quiz Creator";
            badgeClass = "badge-creator";
            brandHref = contextPath + "/creator";
            logoutHref = contextPath + "/creator?action=logout";
            sidebarLinks.append(sidebarLink(contextPath + "/creator?tab=dashboard", "Studio Overview", "dashboard".equals(tab)))
                        .append(sidebarLink(contextPath + "/creator?tab=create", "Create Quiz", "create".equals(tab)))
                        .append(sidebarLink(contextPath + "/creator?tab=myquizzes", "My Quizzes", "myquizzes".equals(tab)))
                        .append(sidebarLink(contextPath + "/creator?tab=questions", "Author Questions", "questions".equals(tab)))
                        .append(sidebarLink(contextPath + "/creator?tab=results", "Student Results", "results".equals(tab)))
                        .append(sidebarLink(contextPath + "/creator?tab=feedback", "Participant Feedback", "feedback".equals(tab)));
        } else {
            roleClass = "role-participant";
            roleContextLabel = "Participant Learning Desk";
            roleBadgeText = "Participant";
            badgeClass = "badge-participant";
            brandHref = contextPath + "/quiz";
            logoutHref = contextPath + "/quiz?action=logout";
            boolean onResult = uri.endsWith("/result");
            sidebarLinks.append(sidebarLink(contextPath + "/quiz", "Available Quizzes", !onResult))
                        .append(sidebarLink(contextPath + "/result", "My Attempts & Reports", onResult))
                        .append(sidebarLink(contextPath + "/architecture.html", "System Architecture", false));
        }

        String displayName = (userName != null && !userName.isBlank()) ? userName : roleBadgeText;
        String initials = extractInitials(displayName);

        return "<!DOCTYPE html>\n"
                + "<html lang=\"en\">\n"
                + "<head>\n"
                + "  <meta charset=\"UTF-8\">\n"
                + "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n"
                + "  <title>" + escape(title) + " | " + escape(platformName) + "</title>\n"
                + "  <link rel=\"stylesheet\" href=\"" + contextPath + "/css/style.css\">\n"
                + "</head>\n"
                + "<body>\n"
                + "  <div class=\"app-shell " + roleClass + "\">\n"
                + "    <aside id=\"appSidebar\" class=\"app-sidebar\">\n"
                + "      <div>\n"
                + "        <a href=\"" + brandHref + "\" class=\"sidebar-brand\">\n"
                + "          <span class=\"brand-mark\" aria-hidden=\"true\">" + BRAND_SVG + "</span>\n"
                + "          <span class=\"sidebar-brand-text\"><strong>Scholar Studio</strong><span>QuizPlatform 2.0</span></span>\n"
                + "        </a>\n"
                + "        <div class=\"sidebar-nav-section\">\n"
                + "          <div class=\"sidebar-kicker\">Workspace</div>\n"
                + "          <nav class=\"sidebar-nav\">\n"
                + sidebarLinks
                + "          </nav>\n"
                + "        </div>\n"
                + "      </div>\n"
                + "      <div class=\"sidebar-footer\">\n"
                + "        <div class=\"sidebar-user-card\">\n"
                + "          <span class=\"avatar-circle\">" + escape(initials) + "</span>\n"
                + "          <div class=\"sidebar-user-meta\">\n"
                + "            <strong>" + escape(displayName) + "</strong>\n"
                + "            <span>" + escape(roleBadgeText) + "</span>\n"
                + "          </div>\n"
                + "        </div>\n"
                + "        <a href=\"" + logoutHref + "\" class=\"logout-btn\">Sign Out</a>\n"
                + "      </div>\n"
                + "    </aside>\n"
                + "    <div class=\"app-workspace\">\n"
                + "      <div class=\"app-topbar\">\n"
                + "        <div class=\"topbar-left\">\n"
                + "          <button type=\"button\" class=\"mobile-menu-btn\" onclick=\"toggleSidebar()\">Menu</button>\n"
                + "          <div class=\"topbar-breadcrumb\">\n"
                + "            <span class=\"topbar-kicker\">" + escape(roleContextLabel) + "</span>\n"
                + "            <span class=\"topbar-title\">" + escape(title) + "</span>\n"
                + "          </div>\n"
                + "        </div>\n"
                + "        <div class=\"topbar-right\">\n"
                + "          <span class=\"badge badge-pass\">&#9679; JDBC Ready</span>\n"
                + "          <span class=\"user-pill\">" + escape(displayName) + "</span>\n"
                + "          <span class=\"badge " + badgeClass + "\">" + escape(roleBadgeText) + "</span>\n"
                + "        </div>\n"
                + "      </div>\n"
                + "      <main class=\"app-main\">\n"
                + body + "\n"
                + "      </main>\n"
                + "      <footer>\n"
                + "        <p>" + escape(platformName) + " &bull; Scholar Studio 2.0 &bull; Java 17, Servlets, JDBC &amp; MySQL 8</p>\n"
                + "      </footer>\n"
                + "    </div>\n"
                + "  </div>\n"
                + enhancementScript()
                + "</body>\n"
                + "</html>\n";
    }

    private static String sidebarLink(String href, String label, boolean active) {
        return "            <a href=\"" + href + "\" class=\"sidebar-link" + (active ? " active" : "") + "\">"
                + escape(label) + "</a>\n";
    }

    private static String extractInitials(String name) {
        if (name == null || name.isBlank()) {
            return "U";
        }
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        }
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }

    private static String enhancementScript() {
        return "  <script>\n"
                + "  function toggleSidebar() {\n"
                + "    var sb = document.getElementById('appSidebar');\n"
                + "    if (sb) sb.classList.toggle('open');\n"
                + "  }\n"
                + "  (function() {\n"
                + "    var form = document.getElementById('quizForm');\n"
                + "    if (!form) return;\n"
                + "    var blocks = form.querySelectorAll('.question-block');\n"
                + "    if (blocks.length > 0) {\n"
                + "      var jump = document.createElement('div');\n"
                + "      jump.className = 'quiz-jump-bar';\n"
                + "      var lbl = document.createElement('span');\n"
                + "      lbl.style.fontSize = '12px'; lbl.style.fontWeight = '700'; lbl.style.color = '#475569'; lbl.style.marginRight = '6px';\n"
                + "      lbl.textContent = 'Questions:';\n"
                + "      jump.appendChild(lbl);\n"
                + "      var pills = [];\n"
                + "      blocks.forEach(function(blk, idx) {\n"
                + "        blk.id = 'qblock-' + (idx + 1);\n"
                + "        var pill = document.createElement('a');\n"
                + "        pill.href = '#qblock-' + (idx + 1);\n"
                + "        pill.className = 'quiz-jump-pill';\n"
                + "        pill.textContent = String(idx + 1);\n"
                + "        jump.appendChild(pill);\n"
                + "        pills.push({ block: blk, pill: pill });\n"
                + "      });\n"
                + "      form.insertBefore(jump, form.firstChild);\n"
                + "      form.addEventListener('change', function() {\n"
                + "        form.querySelectorAll('.option-card').forEach(function(c) {\n"
                + "          var r = c.querySelector('input[type=\"radio\"]');\n"
                + "          c.classList.toggle('selected', !!(r && r.checked));\n"
                + "        });\n"
                + "        pills.forEach(function(p) {\n"
                + "          var checked = p.block.querySelector('input[type=\"radio\"]:checked');\n"
                + "          p.pill.classList.toggle('answered', !!checked);\n"
                + "        });\n"
                + "      });\n"
                + "    }\n"
                + "  })();\n"
                + "  </script>\n";
    }

    /** Scholar Studio editorial section header with optional step pill and right controls. */
    public static String sectionHeader(String step, String title, String subtitle, String rightHtml) {
        return "<div class=\"section-header\">"
                + "  <div class=\"section-header-left\">"
                + (step != null && !step.isBlank() ? "<span class=\"step-badge\">" + escape(step) + "</span>" : "")
                + "    <div>"
                + "      <h2>" + escape(title) + "</h2>"
                + (subtitle != null && !subtitle.isBlank()
                        ? "<p class=\"subtitle\">" + escape(subtitle) + "</p>"
                        : "")
                + "    </div>"
                + "  </div>"
                + (rightHtml != null && !rightHtml.isBlank()
                        ? "<div class=\"section-header-actions\">" + rightHtml + "</div>"
                        : "")
                + "</div>";
    }

    /** Wraps tables in a responsive horizontal overflow container. */
    public static String tableWrap(String tableHtml) {
        return "<div class=\"table-wrap\">" + tableHtml + "</div>";
    }

    /** Clean empty-state block for web lists and tables. */
    public static String emptyState(String title, String subtitle) {
        return "<div class=\"empty-state\">"
                + "<h4>" + escape(title) + "</h4>"
                + "<p>" + escape(subtitle) + "</p>"
                + "</div>";
    }

    /** Simple alert box used for error, warning, and success notifications. */
    public static String alert(String type, String message) {
        String label = "error".equalsIgnoreCase(type) ? "ERROR"
                : ("warning".equalsIgnoreCase(type) ? "NOTICE" : "OK");
        return "<div class=\"alert " + escape(type) + "\">"
                + "<span class=\"badge\">" + label + "</span>"
                + "<span>" + escape(message) + "</span>"
                + "</div>";
    }

    /** Helper for generating KPI stat blocks. */
    public static String statCard(String label, Object value, String typeClass) {
        return "<div class=\"stat " + (typeClass != null ? typeClass : "") + "\">"
                + "<p class=\"stat-label\">" + escape(label) + "</p>"
                + "<span class=\"stat-num\">" + escape(String.valueOf(value)) + "</span>"
                + "</div>";
    }

    /** Escapes user input to prevent XSS vulnerabilities. */
    public static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    /** Encodes redirect query parameters safely in UTF-8. */
    public static String urlEncode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    /** Returns the session's per-session CSRF token, creating one when absent. */
    public static String getOrCreateCsrfToken(HttpSession session) {
        if (session == null) {
            return "";
        }
        Object existing = session.getAttribute(CSRF_SESSION_KEY);
        if (existing instanceof String token && !token.isBlank()) {
            return token;
        }
        String fresh = UUID.randomUUID().toString();
        session.setAttribute(CSRF_SESSION_KEY, fresh);
        return fresh;
    }

    /** Renders a hidden CSRF input field bound to the active HttpSession. */
    public static String csrfInput(HttpServletRequest request) {
        HttpSession session = request != null ? request.getSession(true) : null;
        return "<input type=\"hidden\" name=\"" + CSRF_PARAM + "\" value=\""
                + escape(getOrCreateCsrfToken(session)) + "\">";
    }

    /** Validates the submitted CSRF token against the session token in constant time. */
    public static boolean isValidCsrfToken(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        HttpSession session = request.getSession(false);
        if (session == null) {
            return false;
        }
        Object expectedObj = session.getAttribute(CSRF_SESSION_KEY);
        String provided = request.getParameter(CSRF_PARAM);
        if (!(expectedObj instanceof String expected) || expected.isBlank()
                || provided == null || provided.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                provided.trim().getBytes(StandardCharsets.UTF_8));
    }
}
