package com.quizplatform;

import com.quizplatform.exception.InvalidLoginException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.gui.QuestionManagementPanel;
import com.quizplatform.gui.UIUtil;
import com.quizplatform.model.Participant;
import com.quizplatform.model.Role;
import com.quizplatform.util.PasswordUtil;
import com.quizplatform.util.ValidationUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.TableCellRenderer;
import java.awt.Component;
import java.awt.image.BufferedImage;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for password hashing, input validation and custom exceptions
 * (no database required).
 */
class ValidationAndExceptionTest {

    @Test
    @DisplayName("SHA-256 hashing is deterministic and never stores plain text")
    void passwordHashingWorks() {
        String hash1 = PasswordUtil.hash("admin123");
        String hash2 = PasswordUtil.hash("admin123");
        String other = PasswordUtil.hash("otherPassword");

        assertEquals(64, hash1.length(), "SHA-256 hex string has 64 characters");
        assertEquals(hash1, hash2, "same input -> same hash");
        assertFalse(hash1.equals(other));
        assertFalse(hash1.contains("admin123"), "hash must not contain the plain password");
        assertTrue(PasswordUtil.matches("admin123", hash1));
        assertFalse(PasswordUtil.matches("wrong", hash1));
    }

    @Test
    @DisplayName("ValidationUtil checks email, duration, password strength and marks")
    void validationHelpersWork() {
        assertTrue(ValidationUtil.isValidEmail("student@quiz.com"));
        assertFalse(ValidationUtil.isValidEmail("not-an-email"));
        assertFalse(ValidationUtil.isValidEmail(null));

        assertTrue(ValidationUtil.isValidDuration(10));
        assertFalse(ValidationUtil.isValidDuration(0));
        assertFalse(ValidationUtil.isValidDuration(5000));

        assertTrue(ValidationUtil.isStrongPassword("123456"));
        assertFalse(ValidationUtil.isStrongPassword("123"));

        assertTrue(ValidationUtil.isBlank("   "));
        assertFalse(ValidationUtil.isBlank("value"));
    }

    @Test
    @DisplayName("Role enum conversion throws IllegalArgumentException for unknown roles")
    void roleConversionRejectsUnknownValues() {
        assertEquals(Role.PARTICIPANT, Role.fromString("participant"));
        assertThrows(IllegalArgumentException.class, () -> Role.fromString("SUPERUSER"));
        assertThrows(IllegalArgumentException.class, () -> Role.fromString(null));
    }

    @Test
    @DisplayName("User.login() raises InvalidLoginException for wrong password and unknown email")
    void loginRaisesCustomException() throws InvalidLoginException {
        // Demonstrates: polymorphic object + overridden login() + custom exception
        Participant participant = new Participant(1, "Student",
                "student@test.com", PasswordUtil.hash("correctPassword"));

        InvalidLoginException wrongPassword = assertThrows(InvalidLoginException.class,
                () -> participant.login("student@test.com", "wrongPassword"));
        assertTrue(wrongPassword.getMessage().contains("Incorrect password"));

        InvalidLoginException unknownEmail = assertThrows(InvalidLoginException.class,
                () -> participant.login("nobody@test.com", "correctPassword"));
        assertTrue(unknownEmail.getMessage().contains("No account found"));

        assertThrows(InvalidLoginException.class,
                () -> participant.login("", "correctPassword"));

        // correct credentials succeed and mark the user as logged in
        assertTrue(participant.login("student@test.com", "correctPassword"));
        assertTrue(participant.isLoggedIn());
        participant.logout();
        assertFalse(participant.isLoggedIn());
    }

    @Test
    @DisplayName("UIUtil.escapeHtml() escapes generics, operators, and quotes safely")
    void uiUtilEscapeHtmlWorks() {
        assertEquals("", UIUtil.escapeHtml(null));
        assertEquals("List&lt;Integer&gt; &amp;&amp; x &lt; 5 &amp;&amp; y &gt; 0",
                UIUtil.escapeHtml("List<Integer> && x < 5 && y > 0"));
        assertEquals("&quot;hello&quot; &#39;T&#39;",
                UIUtil.escapeHtml("\"hello\" 'T'"));
    }

    @Test
    @DisplayName("QuestionManagementPanel.buildQuestion() validates correct option selection and non-blank option text")
    void buildQuestionValidatesCorrectSelection() {
        assertThrows(InvalidQuizException.class, () -> QuestionManagementPanel.buildQuestion(
                1, 0, "Sample question", 1, "", List.of("A", "B", "C", "D"), -1));
        assertThrows(InvalidQuizException.class, () -> QuestionManagementPanel.buildQuestion(
                1, 0, "Sample question", 1, "", List.of("A", "", "C", "D"), 1));
    }

    @Test
    @DisplayName("UIUtil Scholar Studio helpers: vector icons, initials, renderers, sections, and buttons")
    void uiUtilDesignSystemHelpersWork() {
        assertEquals("SA", UIUtil.extractInitials("System Admin"));
        assertEquals("DE", UIUtil.extractInitials("Demo"));
        assertEquals("?", UIUtil.extractInitials("   "));

        // Paint every IconType onto a BufferedImage to verify Graphics2D safety
        BufferedImage canvas = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        var g = canvas.createGraphics();
        try {
            for (UIUtil.IconType type : UIUtil.IconType.values()) {
                Icon icon = UIUtil.vectorIcon(type, 16, UIUtil.PRIMARY);
                assertEquals(16, icon.getIconWidth());
                assertEquals(16, icon.getIconHeight());
                icon.paintIcon(null, g, 0, 0);
            }
        } finally {
            g.dispose();
        }

        // FontMetrics button sizing scales with label length
        JButton shortBtn = UIUtil.primaryButton("OK");
        JButton longBtn = UIUtil.primaryButton("Save Quiz Draft and Continue");
        assertTrue(longBtn.getPreferredSize().width > shortBtn.getPreferredSize().width);
        assertEquals(UIUtil.BUTTON_HEIGHT, shortBtn.getPreferredSize().height);

        // Shared section headers, empty state, and table renderers
        JPanel numbered = UIUtil.numberedSectionHeader("01", "Quiz Catalog", "Subtitle", null);
        assertTrue(numbered.getComponentCount() > 0);
        JPanel empty = UIUtil.emptyState("No Quizzes", "Create one to get started");
        assertTrue(empty.getComponentCount() > 0);

        JTable table = UIUtil.readOnlyTable(UIUtil.emptyModel("Status", "Score"));
        TableCellRenderer statusRenderer = UIUtil.statusBadgeRenderer();
        Component statusCell = statusRenderer.getTableCellRendererComponent(table, "APPROVED", false, false, 0, 0);
        assertEquals(UIUtil.SURFACE, statusCell.getBackground());
        Component selectedCell = statusRenderer.getTableCellRendererComponent(table, "PENDING_APPROVAL", true, false, 1, 0);
        assertEquals(UIUtil.SELECTED_ROW, selectedCell.getBackground());

        TableCellRenderer pctRenderer = UIUtil.percentageBadgeRenderer(60.0);
        Component pctCell = pctRenderer.getTableCellRendererComponent(table, "80.0%", false, false, 1, 1);
        assertEquals(UIUtil.ZEBRA_ROW, pctCell.getBackground());
    }
}
