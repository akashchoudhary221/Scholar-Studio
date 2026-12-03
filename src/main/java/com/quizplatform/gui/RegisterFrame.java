package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidUserException;
import com.quizplatform.service.AuthenticationService;
import com.quizplatform.service.SystemSettingsService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Scholar Studio 2.0 Split Editorial Participant Registration Window.
 * Preserves all participant registration validation and AuthenticationService wiring.
 */
public class RegisterFrame extends JFrame {

    private final LoginFrame parent;
    private final JTextField nameField = new JTextField(24);
    private final JTextField emailField = new JTextField(24);
    private final JPasswordField passwordField = new JPasswordField(24);
    private final JPasswordField confirmField = new JPasswordField(24);
    private final JLabel messageLabel = new JLabel(" ", SwingConstants.LEFT);

    private final AuthenticationService authService = new AuthenticationService();

    public RegisterFrame(LoginFrame parent) {
        this.parent = parent;
        setTitle("Register Participant Account - " + new SystemSettingsService().getPlatformName());
        setSize(1040, 680);
        setMinimumSize(new Dimension(980, 640));
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(UIUtil.BACKGROUND);

        JPanel split = new JPanel(new GridBagLayout());
        split.setBackground(UIUtil.BACKGROUND);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1.0;

        gc.gridx = 0;
        gc.weightx = 0.44;
        split.add(LoginFrame.buildShowcasePanel(
                "PARTICIPANT ENROLLMENT",
                "Join Scholar Studio & Track Your Assessment Mastery",
                "Create a participant account to attempt timed quizzes, examine answer rationales, and follow faculty feedback.",
                new String[][]{
                        {"1. Academic Profile", "Full name & unique verified email address"},
                        {"2. SHA-256 Security", "Salted credential hashing stored safely in MySQL"},
                        {"3. Instant Participation", "Immediate access to all admin-approved quizzes"}
                },
                UIUtil.IconType.PROFILE
        ), gc);

        gc.gridx = 1;
        gc.weightx = 0.56;
        split.add(buildWorkspace(), gc);

        add(split, BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                backToLogin();
            }
        });
    }

    private JScrollPane buildWorkspace() {
        JPanel workspace = new UIUtil.ViewportWidthPanel();
        workspace.setLayout(new GridBagLayout());
        workspace.setBackground(UIUtil.BACKGROUND);
        workspace.setBorder(BorderFactory.createEmptyBorder(16, 24, 16, 24));

        UIUtil.RoundedCardPanel formCard = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        formCard.setAccent(UIUtil.SUCCESS, UIUtil.AccentPosition.TOP);
        formCard.setBorder(BorderFactory.createEmptyBorder(20, 22, 18, 22));
        formCard.setMaximumSize(new Dimension(480, Integer.MAX_VALUE));

        JPanel headingStack = new JPanel();
        headingStack.setLayout(new BoxLayout(headingStack, BoxLayout.Y_AXIS));
        headingStack.setOpaque(false);
        JLabel kicker = UIUtil.kickerLabel("PARTICIPANT REGISTRATION", UIUtil.SUCCESS_TEXT);
        kicker.setAlignmentX(LEFT_ALIGNMENT);
        JLabel title = new JLabel("Create your Scholar account");
        title.setFont(UIUtil.subTitleFont().deriveFont(18.5f));
        title.setForeground(UIUtil.TEXT);
        title.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));
        title.setAlignmentX(LEFT_ALIGNMENT);
        JTextArea sub = new JTextArea("Self-registered accounts are granted the Participant role") {
            @Override
            public Dimension getPreferredSize() {
                int targetW = headingStack.getWidth() > 40 ? headingStack.getWidth() : 280;
                if (getSize().width != targetW) {
                    setSize(new Dimension(targetW, Short.MAX_VALUE));
                }
                Dimension d = super.getPreferredSize();
                return new Dimension(Math.min(d.width, targetW), d.height);
            }
        };
        sub.setFont(UIUtil.smallFont());
        sub.setForeground(UIUtil.TEXT_SECONDARY);
        sub.setOpaque(false);
        sub.setLineWrap(true);
        sub.setWrapStyleWord(true);
        sub.setEditable(false);
        sub.setFocusable(false);
        sub.setBorder(null);
        sub.setAlignmentX(LEFT_ALIGNMENT);
        headingStack.add(kicker);
        headingStack.add(Box.createVerticalStrut(4));
        headingStack.add(title);
        headingStack.add(Box.createVerticalStrut(4));
        headingStack.add(sub);
        formCard.add(headingStack, BorderLayout.NORTH);

        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.weightx = 1.0;
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;

        UIUtil.styleField(nameField);
        UIUtil.styleField(emailField);
        UIUtil.styleField(passwordField);
        UIUtil.styleField(confirmField);
        nameField.setPreferredSize(new Dimension(200, 42));
        nameField.setMinimumSize(new Dimension(140, 42));
        emailField.setPreferredSize(new Dimension(200, 42));
        emailField.setMinimumSize(new Dimension(140, 42));
        passwordField.setPreferredSize(new Dimension(160, 42));
        passwordField.setMinimumSize(new Dimension(120, 42));
        confirmField.setPreferredSize(new Dimension(160, 42));
        confirmField.setMinimumSize(new Dimension(120, 42));

        JPanel passwordRow = UIUtil.passwordFieldWithToggle(passwordField);
        JPanel confirmRow = UIUtil.passwordFieldWithToggle(confirmField);

        gc.gridy = 0;
        gc.insets = new Insets(0, 0, 4, 0);
        fields.add(UIUtil.fieldLabel("Full Name"), gc);
        gc.gridy = 1;
        gc.insets = new Insets(0, 0, 10, 0);
        fields.add(nameField, gc);

        gc.gridy = 2;
        gc.insets = new Insets(0, 0, 4, 0);
        fields.add(UIUtil.fieldLabel("Email Address"), gc);
        gc.gridy = 3;
        gc.insets = new Insets(0, 0, 10, 0);
        fields.add(emailField, gc);

        gc.gridy = 4;
        gc.insets = new Insets(0, 0, 4, 0);
        fields.add(UIUtil.fieldLabel("Password (minimum 6 characters)"), gc);
        gc.gridy = 5;
        gc.insets = new Insets(0, 0, 10, 0);
        fields.add(passwordRow, gc);

        gc.gridy = 6;
        gc.insets = new Insets(0, 0, 4, 0);
        fields.add(UIUtil.fieldLabel("Confirm Password"), gc);
        gc.gridy = 7;
        gc.insets = new Insets(0, 0, 6, 0);
        fields.add(confirmRow, gc);

        messageLabel.setFont(UIUtil.smallBoldFont());
        messageLabel.setForeground(UIUtil.DANGER);
        messageLabel.setMinimumSize(new Dimension(0, 18));
        gc.gridy = 8;
        gc.insets = new Insets(2, 0, 8, 0);
        fields.add(messageLabel, gc);

        JButton registerButton = UIUtil.primaryButton("Register Now");
        registerButton.setPreferredSize(new Dimension(200, 42));
        registerButton.setMinimumSize(new Dimension(140, 42));
        registerButton.setIcon(UIUtil.vectorIcon(UIUtil.IconType.CHECK, 15, Color.WHITE));
        registerButton.setDisabledIcon(UIUtil.vectorIcon(UIUtil.IconType.CHECK, 15, UIUtil.TEXT_SUBTLE));
        registerButton.setIconTextGap(8);

        JButton backButton = UIUtil.secondaryButton("Back to Sign In");

        gc.gridy = 9;
        gc.insets = new Insets(0, 0, 10, 0);
        fields.add(registerButton, gc);

        JPanel backWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        backWrap.setOpaque(false);
        backWrap.add(backButton);
        gc.gridy = 10;
        gc.insets = new Insets(0, 0, 0, 0);
        fields.add(backWrap, gc);

        formCard.add(fields, BorderLayout.CENTER);

        GridBagConstraints outer = new GridBagConstraints();
        outer.fill = GridBagConstraints.HORIZONTAL;
        outer.weightx = 1.0;
        workspace.add(formCard, outer);

        registerButton.addActionListener(e -> performRegister());
        confirmField.addActionListener(e -> performRegister());
        backButton.addActionListener(e -> backToLogin());

        JScrollPane scroll = new JScrollPane(workspace,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(UIUtil.BACKGROUND);
        return scroll;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(UIUtil.SURFACE);
        footer.setPreferredSize(new Dimension(0, 42));
        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIUtil.BORDER),
                BorderFactory.createEmptyBorder(4, UIUtil.SPACE_XL, 4, UIUtil.SPACE_XL)));

        JLabel info = new JLabel("Scholar Studio 2.0  •  Participant Registration");
        info.setFont(UIUtil.smallFont());
        info.setForeground(UIUtil.TEXT_SECONDARY);
        footer.add(info, BorderLayout.WEST);
        return footer;
    }

    private void performRegister() {
        messageLabel.setText(" ");
        String name = nameField.getText().trim();
        String email = emailField.getText().trim();
        String password = new String(passwordField.getPassword());
        String confirm = new String(confirmField.getPassword());

        try {
            if (!password.equals(confirm)) {
                throw new InvalidUserException("Passwords do not match.");
            }
            authService.registerParticipant(name, email, password);
            JOptionPane.showMessageDialog(this,
                    "Registration successful!\nYou can now sign in with your email: " + email,
                    "Registration Complete", JOptionPane.INFORMATION_MESSAGE);
            backToLogin();
        } catch (InvalidUserException e) {
            messageLabel.setText(e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(), "Validation Error", JOptionPane.WARNING_MESSAGE);
        } catch (DatabaseException e) {
            messageLabel.setText("Registration failed: " + e.getMessage());
            JOptionPane.showMessageDialog(this, "Database failure:\n" + e.getMessage(), "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void backToLogin() {
        dispose();
        if (parent != null) {
            parent.setVisible(true);
        }
    }
}
