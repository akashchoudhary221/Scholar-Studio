package com.quizplatform.gui;

import com.quizplatform.database.DatabaseConnection;
import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidLoginException;
import com.quizplatform.model.User;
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
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;

/**
 * Scholar Studio 2.0 Split Editorial Hero + Sign-In Window.
 * Preserves AuthenticationService login and polymorphic user.displayDashboard() routing.
 */
public class LoginFrame extends JFrame {

    private static final Color BRAND_TEXT_MUTED = new Color(0xCB, 0xD5, 0xE1);

    private final JTextField emailField = new JTextField(24);
    private final JPasswordField passwordField = new JPasswordField(24);
    private final JLabel messageLabel = new JLabel(" ", SwingConstants.LEFT);
    private final JLabel dbStatusLabel = new JLabel("Checking MySQL connection...", SwingConstants.LEFT);
    private final JButton retryDbButton = UIUtil.compactSecondaryButton("Retry");

    private final AuthenticationService authService = new AuthenticationService();

    public LoginFrame() {
        setTitle(new SystemSettingsService().getPlatformName() + " - Sign In");
        setSize(1040, 680);
        setMinimumSize(new Dimension(980, 640));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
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
        split.add(buildShowcasePanel(
                "SCHOLAR STUDIO 2.0",
                "Master Java & CS Fundamentals Through Timed Assessments",
                "An editorial assessment workspace uniting timed evaluations, automated scoring, faculty authoring, and role-safe governance.",
                new String[][]{
                        {"Timed Assessment Arena", "Live countdown timer, question navigator & auto-submit"},
                        {"Authoring & Review Studio", "Draft A-D question banks with admin approval workflow"},
                        {"Instant Result Analytics", "Scorecards, correct-key explanations & mentor feedback"}
                },
                UIUtil.IconType.MORTARBOARD
        ), gc);

        gc.gridx = 1;
        gc.weightx = 0.56;
        split.add(buildWorkspace(), gc);

        add(split, BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);

        checkDatabaseAsync(false);
    }

    /**
     * Shared Scholar Studio 2.0 left brand showcase with subtle Graphics2D concentric vector rings.
     */
    static JPanel buildShowcasePanel(String editionLabel, String headline, String subcopy,
                                      String[][] features, UIUtil.IconType iconType) {
        JPanel showcase = new JPanel(new BorderLayout(0, UIUtil.SPACE_LG)) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int w = getWidth();
                    int h = getHeight();

                    // Subtle diagonal highlight glow in top-right & bottom-left
                    g2.setColor(new Color(0x1A, 0x25, 0x4B));
                    g2.fill(new Ellipse2D.Double(w * 0.42, -h * 0.18, w * 0.85, w * 0.85));

                    g2.setStroke(new BasicStroke(1.2f));
                    g2.setColor(new Color(255, 255, 255, 18));
                    g2.draw(new Ellipse2D.Double(w * 0.48, -h * 0.10, w * 0.72, w * 0.72));
                    g2.draw(new Ellipse2D.Double(w * 0.58, 0, w * 0.50, w * 0.50));

                    g2.setColor(new Color(0xF5, 0x9E, 0x0B, 28));
                    g2.draw(new Ellipse2D.Double(-w * 0.25, h * 0.64, w * 0.72, w * 0.72));
                    g2.setColor(new Color(255, 255, 255, 14));
                    g2.draw(new Ellipse2D.Double(-w * 0.16, h * 0.70, w * 0.52, w * 0.52));
                } finally {
                    g2.dispose();
                }
            }
        };
        showcase.setBackground(UIUtil.PRIMARY);
        showcase.setPreferredSize(new Dimension(410, 600));
        showcase.setMinimumSize(new Dimension(340, 500));
        showcase.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(3, 0, 0, 0, UIUtil.WARNING),
                BorderFactory.createEmptyBorder(26, 24, 22, 24)));

        // Top Brand Mark
        JPanel brandRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brandRow.setOpaque(false);
        JLabel markBox = new JLabel(UIUtil.vectorIcon(iconType, 20, UIUtil.WARNING), SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(UIUtil.SECONDARY);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(new Color(255, 255, 255, 28));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        markBox.setPreferredSize(new Dimension(38, 38));

        JPanel brandTitles = new JPanel();
        brandTitles.setLayout(new BoxLayout(brandTitles, BoxLayout.Y_AXIS));
        brandTitles.setOpaque(false);
        JLabel appName = new JLabel("QuizPlatform");
        appName.setFont(UIUtil.subTitleFont());
        appName.setForeground(Color.WHITE);
        JLabel editionLbl = new JLabel(editionLabel);
        editionLbl.setFont(UIUtil.kickerFont());
        editionLbl.setForeground(new Color(0x93, 0xC5, 0xFD));
        brandTitles.add(appName);
        brandTitles.add(editionLbl);

        brandRow.add(markBox);
        brandRow.add(brandTitles);
        showcase.add(brandRow, BorderLayout.NORTH);

        // Center Hero Headline + Features
        JPanel center = new JPanel(new GridBagLayout());
        center.setOpaque(false);
        GridBagConstraints cc = new GridBagConstraints();
        cc.gridx = 0;
        cc.weightx = 1.0;
        cc.fill = GridBagConstraints.HORIZONTAL;
        cc.anchor = GridBagConstraints.WEST;

        JTextArea headlineArea = new JTextArea(headline) {
            @Override
            public Dimension getPreferredSize() {
                int parentW = getParent() != null && getParent().getWidth() > 80 ? getParent().getWidth() - 14 : 265;
                int targetW = Math.max(200, parentW);
                if (getSize().width != targetW) {
                    setSize(new Dimension(targetW, Short.MAX_VALUE));
                }
                Dimension d = super.getPreferredSize();
                return new Dimension(Math.min(d.width, targetW), d.height);
            }
        };
        headlineArea.setFont(new Font("Segoe UI", Font.BOLD, 20));
        headlineArea.setForeground(Color.WHITE);
        headlineArea.setOpaque(false);
        headlineArea.setLineWrap(true);
        headlineArea.setWrapStyleWord(true);
        headlineArea.setEditable(false);
        headlineArea.setFocusable(false);
        headlineArea.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));

        JTextArea introArea = new JTextArea(subcopy) {
            @Override
            public Dimension getPreferredSize() {
                int parentW = getParent() != null && getParent().getWidth() > 80 ? getParent().getWidth() - 16 : 265;
                int targetW = Math.max(200, parentW);
                if (getSize().width != targetW) {
                    setSize(new Dimension(targetW, Short.MAX_VALUE));
                }
                Dimension d = super.getPreferredSize();
                return new Dimension(Math.min(d.width, targetW), d.height);
            }
        };
        introArea.setFont(UIUtil.normalFont());
        introArea.setForeground(BRAND_TEXT_MUTED);
        introArea.setOpaque(false);
        introArea.setLineWrap(true);
        introArea.setWrapStyleWord(true);
        introArea.setEditable(false);
        introArea.setFocusable(false);
        introArea.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 14));

        cc.gridy = 0;
        cc.insets = new Insets(0, 0, 10, 0);
        center.add(headlineArea, cc);

        cc.gridy = 1;
        cc.insets = new Insets(0, 0, 22, 0);
        center.add(introArea, cc);

        UIUtil.IconType[] featureIcons = {
                UIUtil.IconType.TIMER, UIUtil.IconType.QUESTIONS, UIUtil.IconType.ANALYTICS
        };
        for (int i = 0; i < features.length; i++) {
            cc.gridy = 2 + i;
            cc.insets = new Insets(0, 0, i < features.length - 1 ? 12 : 0, 0);
            center.add(buildFeatureRow(
                    featureIcons[i % featureIcons.length],
                    features[i][0],
                    features[i][1]), cc);
        }

        showcase.add(center, BorderLayout.CENTER);

        // Bottom Marigold Stack Pill
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bottom.setOpaque(false);
        JLabel techPill = UIUtil.badge("Java 17  •  JDBC  •  MySQL 8", UIUtil.WARNING_LIGHT, UIUtil.WARNING_TEXT);
        techPill.setFont(UIUtil.smallBoldFont());
        bottom.add(techPill);
        showcase.add(bottom, BorderLayout.SOUTH);

        return showcase;
    }

    private static JPanel buildFeatureRow(UIUtil.IconType iconType, String title, String desc) {
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);

        JLabel iconBox = new JLabel(UIUtil.vectorIcon(iconType, 16, UIUtil.WARNING), SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(UIUtil.SECONDARY);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        iconBox.setPreferredSize(new Dimension(34, 34));

        JPanel txt = new JPanel();
        txt.setLayout(new BoxLayout(txt, BoxLayout.Y_AXIS));
        txt.setOpaque(false);
        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(UIUtil.boldFont());
        titleLbl.setForeground(Color.WHITE);
        titleLbl.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));
        titleLbl.setAlignmentX(LEFT_ALIGNMENT);

        JTextArea descLbl = new JTextArea(desc) {
            @Override
            public Dimension getPreferredSize() {
                int targetW = txt.getWidth() > 40 ? txt.getWidth() - 8 : 230;
                if (getSize().width != targetW) {
                    setSize(new Dimension(targetW, Short.MAX_VALUE));
                }
                Dimension d = super.getPreferredSize();
                return new Dimension(Math.min(d.width, targetW), d.height);
            }
        };
        descLbl.setFont(UIUtil.smallFont());
        descLbl.setForeground(BRAND_TEXT_MUTED);
        descLbl.setOpaque(false);
        descLbl.setLineWrap(true);
        descLbl.setWrapStyleWord(true);
        descLbl.setEditable(false);
        descLbl.setFocusable(false);
        descLbl.setBorder(null);
        descLbl.setAlignmentX(LEFT_ALIGNMENT);

        txt.add(titleLbl);
        txt.add(Box.createVerticalStrut(2));
        txt.add(descLbl);

        row.add(iconBox, BorderLayout.WEST);
        row.add(txt, BorderLayout.CENTER);
        return row;
    }

    private JScrollPane buildWorkspace() {
        JPanel workspace = new UIUtil.ViewportWidthPanel();
        workspace.setLayout(new GridBagLayout());
        workspace.setBackground(UIUtil.BACKGROUND);
        workspace.setBorder(BorderFactory.createEmptyBorder(18, 24, 18, 24));

        JPanel stack = new JPanel();
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        stack.setOpaque(false);
        stack.setMaximumSize(new Dimension(480, Integer.MAX_VALUE));

        UIUtil.RoundedCardPanel authCard = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_LG));
        authCard.setAccent(UIUtil.ACCENT, UIUtil.AccentPosition.TOP);
        authCard.setBorder(BorderFactory.createEmptyBorder(22, 22, 20, 22));
        authCard.setAlignmentX(LEFT_ALIGNMENT);

        // Card Heading
        JPanel headingStack = new JPanel();
        headingStack.setLayout(new BoxLayout(headingStack, BoxLayout.Y_AXIS));
        headingStack.setOpaque(false);

        JLabel kicker = UIUtil.kickerLabel("ACCOUNT ACCESS", UIUtil.ACCENT);
        kicker.setAlignmentX(LEFT_ALIGNMENT);
        JLabel welcomeTitle = new JLabel("Welcome back");
        welcomeTitle.setFont(UIUtil.heroFont());
        welcomeTitle.setForeground(UIUtil.TEXT);
        welcomeTitle.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));
        welcomeTitle.setAlignmentX(LEFT_ALIGNMENT);

        JTextArea sub = new JTextArea("Enter your credentials to open your Scholar Studio workspace") {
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
        headingStack.add(welcomeTitle);
        headingStack.add(Box.createVerticalStrut(4));
        headingStack.add(sub);
        authCard.add(headingStack, BorderLayout.NORTH);

        // Form Fields (spacious 42px inputs)
        JPanel fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.WEST;

        UIUtil.styleField(emailField);
        UIUtil.styleField(passwordField);
        emailField.setPreferredSize(new Dimension(200, 42));
        emailField.setMinimumSize(new Dimension(140, 42));
        passwordField.setPreferredSize(new Dimension(160, 42));
        passwordField.setMinimumSize(new Dimension(120, 42));
        JPanel passwordRow = UIUtil.passwordFieldWithToggle(passwordField);

        gc.gridy = 0;
        gc.insets = new Insets(0, 0, 6, 0);
        fields.add(UIUtil.fieldLabel("Email Address"), gc);
        gc.gridy = 1;
        gc.insets = new Insets(0, 0, 14, 0);
        fields.add(emailField, gc);

        gc.gridy = 2;
        gc.insets = new Insets(0, 0, 6, 0);
        fields.add(UIUtil.fieldLabel("Password"), gc);
        gc.gridy = 3;
        gc.insets = new Insets(0, 0, 6, 0);
        fields.add(passwordRow, gc);

        messageLabel.setFont(UIUtil.smallBoldFont());
        messageLabel.setForeground(UIUtil.DANGER);
        messageLabel.setMinimumSize(new Dimension(0, 18));
        gc.gridy = 4;
        gc.insets = new Insets(2, 0, 10, 0);
        fields.add(messageLabel, gc);

        JButton loginButton = UIUtil.primaryButton("Sign In");
        loginButton.setPreferredSize(new Dimension(200, 42));
        loginButton.setMinimumSize(new Dimension(140, 42));
        loginButton.setIcon(UIUtil.vectorIcon(UIUtil.IconType.ARROW_RIGHT, 15, Color.WHITE));
        loginButton.setDisabledIcon(UIUtil.vectorIcon(UIUtil.IconType.ARROW_RIGHT, 15, UIUtil.TEXT_SUBTLE));
        loginButton.setIconTextGap(8);
        loginButton.setHorizontalTextPosition(SwingConstants.LEFT);

        gc.gridy = 5;
        gc.insets = new Insets(0, 0, 12, 0);
        fields.add(loginButton, gc);

        JPanel secondaryLinks = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        secondaryLinks.setOpaque(false);
        JButton registerButton = UIUtil.secondaryButton("Create Account");
        JButton exitButton = UIUtil.compactSecondaryButton("Exit");
        secondaryLinks.add(registerButton, BorderLayout.WEST);
        JPanel exitWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 3));
        exitWrap.setOpaque(false);
        exitWrap.add(exitButton);
        secondaryLinks.add(exitWrap, BorderLayout.EAST);

        gc.gridy = 6;
        gc.insets = new Insets(0, 0, 0, 0);
        fields.add(secondaryLinks, gc);

        authCard.add(fields, BorderLayout.CENTER);
        stack.add(authCard);
        stack.add(Box.createVerticalStrut(14));

        // Compact Demo Accounts Reference Card
        UIUtil.RoundedCardPanel demoCard = new UIUtil.RoundedCardPanel(new BorderLayout(0, 4));
        demoCard.setCardBackground(UIUtil.SURFACE_ELEVATED);
        demoCard.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));
        demoCard.setAlignmentX(LEFT_ALIGNMENT);

        JPanel demoHeaderRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        demoHeaderRow.setOpaque(false);
        demoHeaderRow.add(UIUtil.badge("DEMO", UIUtil.WARNING_LIGHT, UIUtil.WARNING_TEXT));
        JLabel demoTitle = new JLabel("Evaluator Quick Accounts");
        demoTitle.setFont(UIUtil.smallBoldFont());
        demoTitle.setForeground(UIUtil.TEXT);
        demoHeaderRow.add(demoTitle);

        JTextArea demoList = new JTextArea(
                "Admin: admin@quiz.com / admin123   •   Creator: creator@quiz.com / creator123\n"
                        + "Participant: student@quiz.com / student123") {
            @Override
            public Dimension getPreferredSize() {
                int targetW = demoCard.getWidth() > 60 ? demoCard.getWidth() - 36 : 260;
                if (getSize().width != targetW) {
                    setSize(new Dimension(targetW, Short.MAX_VALUE));
                }
                Dimension d = super.getPreferredSize();
                return new Dimension(Math.min(d.width, targetW), d.height);
            }
        };
        demoList.setFont(UIUtil.smallFont());
        demoList.setForeground(UIUtil.TEXT_SECONDARY);
        demoList.setOpaque(false);
        demoList.setLineWrap(true);
        demoList.setWrapStyleWord(true);
        demoList.setEditable(false);
        demoList.setFocusable(false);
        demoList.setBorder(BorderFactory.createEmptyBorder(2, 0, 0, 0));

        demoCard.add(demoHeaderRow, BorderLayout.NORTH);
        demoCard.add(demoList, BorderLayout.CENTER);
        stack.add(demoCard);

        GridBagConstraints outer = new GridBagConstraints();
        outer.fill = GridBagConstraints.HORIZONTAL;
        outer.weightx = 1.0;
        workspace.add(stack, outer);

        // Action listeners
        loginButton.addActionListener(e -> performLogin());
        emailField.addActionListener(e -> passwordField.requestFocusInWindow());
        passwordField.addActionListener(e -> performLogin());
        registerButton.addActionListener(e -> {
            new RegisterFrame(this).setVisible(true);
            setVisible(false);
        });
        exitButton.addActionListener(e -> System.exit(0));

        JScrollPane scroll = new JScrollPane(workspace,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(UIUtil.BACKGROUND);
        return scroll;
    }

    private JPanel buildFooter() {
        JPanel dbBar = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        dbBar.setBackground(UIUtil.SURFACE);
        dbBar.setPreferredSize(new Dimension(0, 42));
        dbBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIUtil.BORDER),
                BorderFactory.createEmptyBorder(4, UIUtil.SPACE_XL, 4, UIUtil.SPACE_XL)));

        dbStatusLabel.setFont(UIUtil.smallBoldFont());
        dbStatusLabel.setForeground(UIUtil.TEXT_SECONDARY);
        dbStatusLabel.setIcon(UIUtil.vectorIcon(UIUtil.IconType.DATABASE, 14, UIUtil.TEXT_SECONDARY));
        dbStatusLabel.setIconTextGap(8);
        dbStatusLabel.setMinimumSize(new Dimension(0, 20));
        dbBar.add(dbStatusLabel, BorderLayout.CENTER);

        retryDbButton.setIcon(UIUtil.vectorIcon(UIUtil.IconType.REFRESH, 13, UIUtil.TEXT));
        retryDbButton.setIconTextGap(6);
        retryDbButton.addActionListener(e -> checkDatabaseAsync(true));

        JPanel retryWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 1));
        retryWrap.setOpaque(false);
        retryWrap.add(retryDbButton);
        dbBar.add(retryWrap, BorderLayout.EAST);

        return dbBar;
    }

    private void checkDatabaseAsync(boolean showDialogOnFailure) {
        retryDbButton.setEnabled(false);
        dbStatusLabel.setText("Checking MySQL connection...");
        dbStatusLabel.setForeground(UIUtil.TEXT_SECONDARY);
        dbStatusLabel.setIcon(UIUtil.vectorIcon(UIUtil.IconType.DATABASE, 14, UIUtil.TEXT_SECONDARY));
        dbStatusLabel.setToolTipText(null);

        Thread checkThread = new Thread(() -> {
            DatabaseConnection.ConnectionStatus status = DatabaseConnection.checkConnection();
            SwingUtilities.invokeLater(() -> {
                applyDatabaseStatus(status);
                retryDbButton.setEnabled(true);
                if (!status.isConnected() && showDialogOnFailure) {
                    JOptionPane.showMessageDialog(this,
                            "Database connection failed:\n" + status.getMessage()
                                    + "\n\nTarget: " + status.getTarget()
                                    + "\nVerify MySQL is running and check src/main/resources/config.properties.",
                            "Database Connectivity Check", JOptionPane.WARNING_MESSAGE);
                }
            });
        }, "DB-Check-Thread");
        checkThread.setDaemon(true);
        checkThread.start();
    }

    private void applyDatabaseStatus(DatabaseConnection.ConnectionStatus status) {
        if (status.isConnected()) {
            dbStatusLabel.setText("● MySQL Connected (" + summarizeTarget(status.getTarget()) + ")");
            dbStatusLabel.setForeground(UIUtil.SUCCESS_TEXT);
            dbStatusLabel.setIcon(UIUtil.vectorIcon(UIUtil.IconType.DATABASE, 14, UIUtil.SUCCESS));
            dbStatusLabel.setToolTipText(status.getMessage() + " (" + status.getTarget() + ")");
        } else {
            dbStatusLabel.setText("● Database Disconnected — " + status.getMessage());
            dbStatusLabel.setForeground(UIUtil.DANGER_TEXT);
            dbStatusLabel.setIcon(UIUtil.vectorIcon(UIUtil.IconType.DATABASE, 14, UIUtil.DANGER));
            dbStatusLabel.setToolTipText(status.getMessage());
        }
        dbStatusLabel.revalidate();
        dbStatusLabel.repaint();
    }

    private String summarizeTarget(String target) {
        if (target == null) {
            return "";
        }
        int queryIdx = target.indexOf('?');
        int paramIdx = target.indexOf(';');
        int cut = -1;
        if (queryIdx > 0 && paramIdx > 0) {
            cut = Math.min(queryIdx, paramIdx);
        } else if (queryIdx > 0) {
            cut = queryIdx;
        } else if (paramIdx > 0) {
            cut = paramIdx;
        }
        if (cut > 0 && target.length() > 48) {
            return target.substring(0, cut);
        }
        return target;
    }

    private void performLogin() {
        messageLabel.setText(" ");
        String email = emailField.getText().trim();
        String password = new String(passwordField.getPassword());

        try {
            User user = authService.login(email, password);
            user.displayDashboard();
            dispose();
        } catch (InvalidLoginException e) {
            messageLabel.setText(e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(), "Sign In Failed", JOptionPane.ERROR_MESSAGE);
        } catch (DatabaseException e) {
            checkDatabaseAsync(false);
            messageLabel.setText("Database unavailable — check MySQL connection.");
            JOptionPane.showMessageDialog(this,
                    "Database connection failure:\n" + e.getMessage()
                            + "\n\nVerify MySQL is running and check src/main/resources/config.properties.",
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
