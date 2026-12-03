package com.quizplatform.gui;

import com.quizplatform.database.DatabaseConnection;
import com.quizplatform.model.Role;
import com.quizplatform.model.User;
import com.quizplatform.service.SystemSettingsService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Unified Scholar Studio 2.0 application shell across Admin, Quiz Creator, and Participant.
 *
 * NORTH  -> 64px Workspace Top Bar (breadcrumb + dynamic view title | live DB pill + user profile & role pill)
 * WEST   -> 230px Deep Scholar Navy (#111936) sidebar with mortarboard brand header, role-tinted nav pills, and user card
 * CENTER -> CardLayout workspace displaying role-specific panels
 * SOUTH  -> 34px status bar
 */
public abstract class DashboardFrame extends JFrame {

    private static final Color SIDEBAR_MUTED_TEXT = new Color(0xCB, 0xD5, 0xE1);
    private static final Color SIDEBAR_SUBTLE_TEXT = new Color(0x94, 0xA3, 0xB8);

    protected final User currentUser;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentPanel = new JPanel(cardLayout);
    private final JPanel navButtonContainer = new JPanel();
    private final JLabel statusLabel = new JLabel("System Ready");
    private final JLabel dbStatusPillLabel = new JLabel("Checking DB...");
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();
    private final Map<String, String> viewTitles = new LinkedHashMap<>();
    private final Map<String, UIUtil.IconType> buttonIcons = new LinkedHashMap<>();

    private JLabel headerNameLabel;
    private JLabel headerAvatarLabel;
    private JLabel sidebarUserNameLabel;
    private JLabel sidebarAvatarLabel;
    private JLabel headerBreadcrumbLabel;
    private JLabel headerTitleLabel;
    private String currentActiveCard = "";
    private Color dbPillBg = UIUtil.SURFACE_ELEVATED;
    private Color dbPillFg = UIUtil.TEXT_SECONDARY;

    protected DashboardFrame(User user, String windowTitle) {
        this.currentUser = user;
        String platformName = new SystemSettingsService().getPlatformName();
        setTitle(platformName + " - " + windowTitle);
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(1200, 760);
        setMinimumSize(new Dimension(820, 560));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        contentPanel.setBackground(UIUtil.BACKGROUND);

        add(buildHeader(windowTitle), BorderLayout.NORTH);
        add(buildSidebar(), BorderLayout.WEST);
        add(contentPanel, BorderLayout.CENTER);
        add(buildStatusBar(), BorderLayout.SOUTH);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (canLeaveCurrentView("close the application")) {
                    onClosingOrLogout();
                    dispose();
                    System.exit(0);
                }
            }
        });

        refreshDatabaseIndicatorAsync();
    }

    private JPanel buildHeader(String windowTitle) {
        JPanel header = new JPanel(new BorderLayout(UIUtil.SPACE_LG, 0));
        header.setBackground(UIUtil.SURFACE);
        header.setPreferredSize(new Dimension(0, UIUtil.HEADER_HEIGHT));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(2, 0, 0, 0, getRoleAccentColor()),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, UIUtil.BORDER),
                        BorderFactory.createEmptyBorder(UIUtil.SPACE_SM, UIUtil.SPACE_XL, UIUtil.SPACE_SM, UIUtil.SPACE_XL))));

        // Left: Breadcrumb + Dynamic Active View Title
        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setBackground(UIUtil.SURFACE);

        headerBreadcrumbLabel = new JLabel(getRoleContextSubtitle().toUpperCase(Locale.ROOT) + "  /  DASHBOARD");
        headerBreadcrumbLabel.setFont(UIUtil.kickerFont());
        headerBreadcrumbLabel.setForeground(getRoleAccentColor());
        headerBreadcrumbLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));

        headerTitleLabel = new JLabel(windowTitle);
        headerTitleLabel.setFont(UIUtil.subTitleFont());
        headerTitleLabel.setForeground(UIUtil.TEXT);
        headerTitleLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));

        left.add(Box.createVerticalGlue());
        left.add(headerBreadcrumbLabel);
        left.add(Box.createVerticalStrut(2));
        left.add(headerTitleLabel);
        left.add(Box.createVerticalGlue());
        header.add(left, BorderLayout.CENTER);

        // Right: Live DB Status Pill + Initials Avatar + User identity + Role pill
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, UIUtil.SPACE_SM, 6));
        right.setBackground(UIUtil.SURFACE);

        dbStatusPillLabel.setFont(UIUtil.smallBoldFont());
        dbStatusPillLabel.setForeground(dbPillFg);
        dbStatusPillLabel.setIcon(UIUtil.vectorIcon(UIUtil.IconType.DATABASE, 12, UIUtil.TEXT_SECONDARY));
        dbStatusPillLabel.setIconTextGap(6);
        dbStatusPillLabel.setOpaque(false);
        dbStatusPillLabel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));

        JPanel dbPillWrap = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(dbPillBg);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), getHeight(), getHeight()));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        dbPillWrap.setOpaque(false);
        dbPillWrap.add(dbStatusPillLabel, BorderLayout.CENTER);

        headerAvatarLabel = UIUtil.initialsAvatar(currentUser.getName(), getRoleAccentColor(), 34);

        JPanel userText = new JPanel();
        userText.setLayout(new BoxLayout(userText, BoxLayout.Y_AXIS));
        userText.setBackground(UIUtil.SURFACE);

        headerNameLabel = new JLabel(currentUser.getName());
        headerNameLabel.setFont(UIUtil.labelFont());
        headerNameLabel.setForeground(UIUtil.TEXT);

        JLabel emailLabel = new JLabel(currentUser.getEmail());
        emailLabel.setFont(UIUtil.smallFont());
        emailLabel.setForeground(UIUtil.TEXT_SECONDARY);

        userText.add(headerNameLabel);
        userText.add(emailLabel);

        JLabel roleBadge = UIUtil.statusBadge(currentUser.getRole().getLabel());

        right.add(dbPillWrap);
        right.add(Box.createHorizontalStrut(4));
        right.add(headerAvatarLabel);
        right.add(userText);
        right.add(roleBadge);
        header.add(right, BorderLayout.EAST);

        return header;
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(UIUtil.PRIMARY);
        sidebar.setPreferredSize(new Dimension(UIUtil.SIDEBAR_WIDTH, 100));
        sidebar.setMinimumSize(new Dimension(UIUtil.SIDEBAR_WIDTH, 100));

        // Brand Header
        JPanel brandPanel = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        brandPanel.setBackground(UIUtil.PRIMARY_DARK);
        brandPanel.setPreferredSize(new Dimension(UIUtil.SIDEBAR_WIDTH, UIUtil.HEADER_HEIGHT));
        brandPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UIUtil.SECONDARY),
                BorderFactory.createEmptyBorder(UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG)));

        JLabel brandIcon = new JLabel(UIUtil.vectorIcon(UIUtil.IconType.MORTARBOARD, 22, UIUtil.WARNING));
        brandIcon.setVerticalAlignment(SwingConstants.CENTER);
        brandPanel.add(brandIcon, BorderLayout.WEST);

        JPanel brandText = new JPanel();
        brandText.setLayout(new BoxLayout(brandText, BoxLayout.Y_AXIS));
        brandText.setBackground(UIUtil.PRIMARY_DARK);

        JLabel brandTitle = new JLabel("Scholar Studio");
        brandTitle.setFont(UIUtil.headingFont());
        brandTitle.setForeground(Color.WHITE);

        JLabel brandSub = new JLabel("QuizPlatform 2.0");
        brandSub.setFont(UIUtil.smallFont());
        brandSub.setForeground(SIDEBAR_SUBTLE_TEXT);

        brandText.add(brandTitle);
        brandText.add(brandSub);
        brandPanel.add(brandText, BorderLayout.CENTER);
        sidebar.add(brandPanel, BorderLayout.NORTH);

        // Navigation Section
        JPanel navWrapper = new JPanel(new BorderLayout());
        navWrapper.setBackground(UIUtil.PRIMARY);
        navWrapper.setBorder(BorderFactory.createEmptyBorder(UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_MD, UIUtil.SPACE_MD));

        JLabel navSectionTitle = new JLabel("WORKSPACE");
        navSectionTitle.setFont(UIUtil.kickerFont());
        navSectionTitle.setForeground(SIDEBAR_SUBTLE_TEXT);
        navSectionTitle.setBorder(BorderFactory.createEmptyBorder(0, UIUtil.SPACE_SM, UIUtil.SPACE_SM, 0));
        navWrapper.add(navSectionTitle, BorderLayout.NORTH);

        navButtonContainer.setLayout(new BoxLayout(navButtonContainer, BoxLayout.Y_AXIS));
        navButtonContainer.setBackground(UIUtil.PRIMARY);
        navWrapper.add(navButtonContainer, BorderLayout.CENTER);
        sidebar.add(navWrapper, BorderLayout.CENTER);

        // Bottom: User Mini Card + Sign Out
        JPanel bottom = new JPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        bottom.setBackground(UIUtil.PRIMARY);
        bottom.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIUtil.SECONDARY),
                BorderFactory.createEmptyBorder(UIUtil.SPACE_MD, UIUtil.SPACE_MD, UIUtil.SPACE_MD, UIUtil.SPACE_MD)));

        JPanel userDock = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(UIUtil.SECONDARY);
                g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        userDock.setOpaque(false);
        userDock.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        sidebarAvatarLabel = UIUtil.initialsAvatar(currentUser.getName(), getRoleAccentColor(), 30);
        JPanel dockText = new JPanel();
        dockText.setLayout(new BoxLayout(dockText, BoxLayout.Y_AXIS));
        dockText.setOpaque(false);
        sidebarUserNameLabel = new JLabel(currentUser.getName());
        sidebarUserNameLabel.setFont(UIUtil.smallBoldFont());
        sidebarUserNameLabel.setForeground(Color.WHITE);
        JLabel dockRole = new JLabel(currentUser.getRole().getLabel());
        dockRole.setFont(UIUtil.kickerFont());
        dockRole.setForeground(SIDEBAR_SUBTLE_TEXT);
        dockText.add(sidebarUserNameLabel);
        dockText.add(dockRole);
        userDock.add(sidebarAvatarLabel, BorderLayout.WEST);
        userDock.add(dockText, BorderLayout.CENTER);

        JButton logoutBtn = createLogoutButton();
        bottom.add(userDock, BorderLayout.NORTH);
        bottom.add(logoutBtn, BorderLayout.SOUTH);
        sidebar.add(bottom, BorderLayout.SOUTH);

        return sidebar;
    }

    private JPanel buildStatusBar() {
        JPanel bar = new JPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        bar.setBackground(UIUtil.SURFACE);
        bar.setPreferredSize(new Dimension(0, UIUtil.STATUS_BAR_HEIGHT));
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIUtil.BORDER),
                BorderFactory.createEmptyBorder(0, UIUtil.SPACE_XL, 0, UIUtil.SPACE_XL)));

        statusLabel.setFont(UIUtil.smallFont());
        statusLabel.setForeground(UIUtil.TEXT_SECONDARY);
        bar.add(statusLabel, BorderLayout.WEST);

        JLabel footer = new JLabel("Scholar Studio 2.0  •  Java 17  •  MySQL 8");
        footer.setFont(UIUtil.smallFont());
        footer.setForeground(UIUtil.TEXT_SECONDARY);
        bar.add(footer, BorderLayout.EAST);
        return bar;
    }

    private void refreshDatabaseIndicatorAsync() {
        Thread dbThread = new Thread(() -> {
            DatabaseConnection.ConnectionStatus status = DatabaseConnection.checkConnection();
            SwingUtilities.invokeLater(() -> {
                if (status.isConnected()) {
                    dbPillBg = UIUtil.SUCCESS_LIGHT;
                    dbPillFg = UIUtil.SUCCESS_TEXT;
                    dbStatusPillLabel.setText("● MySQL Connected");
                    dbStatusPillLabel.setForeground(dbPillFg);
                    dbStatusPillLabel.setIcon(UIUtil.vectorIcon(UIUtil.IconType.DATABASE, 12, UIUtil.SUCCESS));
                    dbStatusPillLabel.setToolTipText("Connected to " + status.getTarget());
                } else {
                    dbPillBg = UIUtil.DANGER_LIGHT;
                    dbPillFg = UIUtil.DANGER_TEXT;
                    dbStatusPillLabel.setText("● MySQL Disconnected");
                    dbStatusPillLabel.setForeground(dbPillFg);
                    dbStatusPillLabel.setIcon(UIUtil.vectorIcon(UIUtil.IconType.DATABASE, 12, UIUtil.DANGER));
                    dbStatusPillLabel.setToolTipText(status.getMessage());
                }
                if (dbStatusPillLabel.getParent() != null) {
                    dbStatusPillLabel.getParent().revalidate();
                    dbStatusPillLabel.getParent().repaint();
                    if (dbStatusPillLabel.getParent().getParent() != null) {
                        dbStatusPillLabel.getParent().getParent().revalidate();
                    }
                }
            });
        }, "Dashboard-DB-Check");
        dbThread.setDaemon(true);
        dbThread.start();
    }

    /** Registers a screen in the CardLayout. */
    protected void addCard(String cardName, JComponent card) {
        contentPanel.add(card, cardName);
    }

    /** Adds a button to the sidebar. */
    protected void addSidebarButton(JButton button) {
        navButtonContainer.add(button);
        navButtonContainer.add(Box.createVerticalStrut(UIUtil.SPACE_XS));
    }

    /** Sidebar navigation button painted as a rounded pill with role-tinted glow bar when active. */
    protected JButton createNavButton(String label, String cardName) {
        String cleanLabel = stripLeadingDecorations(label);
        UIUtil.IconType iconType = resolveIconForNav(cardName, cleanLabel);

        JButton button = new JButton(cleanLabel) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean active = Objects.equals(cardName, currentActiveCard);
                Color bg = getBackground();
                if (bg != null && !bg.equals(UIUtil.PRIMARY)) {
                    g2.setColor(bg);
                    g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 10, 10));
                }
                if (active) {
                    g2.setColor(UIUtil.WARNING);
                    g2.fill(new RoundRectangle2D.Float(0, 6, 4, getHeight() - 12, 4, 4));
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        button.setFont(UIUtil.normalFont());
        button.setForeground(SIDEBAR_MUTED_TEXT);
        button.setBackground(UIUtil.PRIMARY);
        button.setIcon(UIUtil.vectorIcon(iconType, 16, SIDEBAR_MUTED_TEXT));
        button.setIconTextGap(10);
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        button.setBorder(BorderFactory.createEmptyBorder(9, 14, 9, 12));
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

        if (cardName != null) {
            navButtons.put(cardName, button);
            viewTitles.put(cardName, cleanLabel);
            buttonIcons.put(cardName, iconType);
            button.addActionListener(e -> showCard(cardName));
        }

        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (!Objects.equals(cardName, currentActiveCard)) {
                    button.setBackground(UIUtil.PRIMARY_HOVER);
                    button.setForeground(Color.WHITE);
                    button.setIcon(UIUtil.vectorIcon(iconType, 16, Color.WHITE));
                    button.repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!Objects.equals(cardName, currentActiveCard)) {
                    button.setBackground(UIUtil.PRIMARY);
                    button.setForeground(SIDEBAR_MUTED_TEXT);
                    button.setIcon(UIUtil.vectorIcon(iconType, 16, SIDEBAR_MUTED_TEXT));
                    button.repaint();
                }
            }
        });

        return button;
    }

    protected JButton createLogoutButton() {
        Icon logoutIcon = UIUtil.vectorIcon(UIUtil.IconType.LOGOUT, 15, Color.WHITE);
        JButton button = new JButton("Sign Out", logoutIcon);
        button.setFont(UIUtil.labelFont());
        button.setForeground(Color.WHITE);
        button.setBackground(UIUtil.DANGER_HOVER);
        button.setIconTextGap(8);
        button.setFocusPainted(false);
        button.setHorizontalAlignment(SwingConstants.CENTER);
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        button.putClientProperty("FlatLaf.style",
                "arc: 10; borderWidth: 0; background: #B91C1C; hoverBackground: #DC2626; "
                        + "foreground: #FFFFFF; margin: 8,12,8,12");
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));

        button.addActionListener(e -> {
            if (!canLeaveCurrentView("log out")) {
                return;
            }
            onClosingOrLogout();
            currentUser.logout();
            dispose();
            new LoginFrame().setVisible(true);
        });

        return button;
    }

    /** Shows the card and updates active navigation state + header breadcrumb. */
    public void showCard(String cardName) {
        if (cardName == null) {
            return;
        }
        if (!currentActiveCard.isEmpty() && !cardName.equals(currentActiveCard)) {
            if (!canLeaveCurrentView("switch to another view")) {
                return;
            }
        }
        currentActiveCard = cardName;
        cardLayout.show(contentPanel, cardName);
        contentPanel.revalidate();
        contentPanel.repaint();

        String displayTitle = resolveHumanViewTitle(cardName);
        statusLabel.setText("Viewing: " + displayTitle);
        statusLabel.revalidate();
        if (headerBreadcrumbLabel != null) {
            headerBreadcrumbLabel.setText(getRoleContextSubtitle().toUpperCase(Locale.ROOT)
                    + "  /  " + displayTitle.toUpperCase(Locale.ROOT));
            headerBreadcrumbLabel.revalidate();
        }
        if (headerTitleLabel != null) {
            headerTitleLabel.setText(displayTitle);
            headerTitleLabel.revalidate();
            if (headerTitleLabel.getParent() != null) {
                headerTitleLabel.getParent().revalidate();
            }
        }

        Color activeNavBg = getRoleActiveNavColor();
        for (Map.Entry<String, JButton> entry : navButtons.entrySet()) {
            String key = entry.getKey();
            JButton btn = entry.getValue();
            UIUtil.IconType iconType = buttonIcons.getOrDefault(key, UIUtil.IconType.DASHBOARD);
            if (key.equals(cardName)) {
                btn.setBackground(activeNavBg);
                btn.setForeground(Color.WHITE);
                btn.setFont(UIUtil.labelFont());
                btn.setIcon(UIUtil.vectorIcon(iconType, 16, Color.WHITE));
            } else {
                btn.setBackground(UIUtil.PRIMARY);
                btn.setForeground(SIDEBAR_MUTED_TEXT);
                btn.setFont(UIUtil.normalFont());
                btn.setIcon(UIUtil.vectorIcon(iconType, 16, SIDEBAR_MUTED_TEXT));
            }
            btn.repaint();
        }
        onCardShown(cardName);
    }

    /** Hook for subclasses to confirm leaving an active workflow (e.g. timed quiz). */
    protected boolean canLeaveCurrentView(String actionDescription) {
        return true;
    }

    /** Hook for subclasses to release background resources on close or logout. */
    protected void onClosingOrLogout() {
    }

    /** Hook for subclasses to refresh a view's data when it becomes visible. */
    protected void onCardShown(String cardName) {
    }

    /** Updates the displayed user name and avatar initials in the header & sidebar immediately. */
    public void updateProfileHeader(String newName) {
        if (newName == null) {
            return;
        }
        if (headerNameLabel != null) {
            headerNameLabel.setText(newName);
            headerNameLabel.revalidate();
            headerNameLabel.repaint();
        }
        if (headerAvatarLabel != null) {
            headerAvatarLabel.setText(UIUtil.extractInitials(newName));
            headerAvatarLabel.revalidate();
            headerAvatarLabel.repaint();
        }
        if (sidebarUserNameLabel != null) {
            sidebarUserNameLabel.setText(newName);
            sidebarUserNameLabel.revalidate();
            sidebarUserNameLabel.repaint();
        }
        if (sidebarAvatarLabel != null) {
            sidebarAvatarLabel.setText(UIUtil.extractInitials(newName));
            sidebarAvatarLabel.revalidate();
            sidebarAvatarLabel.repaint();
        }
    }

    protected String getCurrentActiveCard() {
        return currentActiveCard;
    }

    protected void setStatus(String text) {
        statusLabel.setText(text);
    }

    public User getCurrentUser() {
        return currentUser;
    }

    private Color getRoleAccentColor() {
        if (currentUser.getRole() == Role.ADMIN) {
            return UIUtil.ADMIN_INDIGO;
        }
        if (currentUser.getRole() == Role.QUIZ_CREATOR) {
            return UIUtil.CREATOR_TEAL;
        }
        return UIUtil.ACCENT;
    }

    private Color getRoleActiveNavColor() {
        return getRoleAccentColor();
    }

    private String getRoleContextSubtitle() {
        if (currentUser.getRole() == Role.ADMIN) {
            return "Admin Governance Suite";
        }
        if (currentUser.getRole() == Role.QUIZ_CREATOR) {
            return "Faculty Authoring Studio";
        }
        return "Participant Learning Desk";
    }

    private String resolveHumanViewTitle(String cardName) {
        String registered = viewTitles.get(cardName);
        if (registered != null && !registered.isBlank()) {
            return registered;
        }
        return switch (cardName) {
            case "attempt" -> "Active Quiz Session";
            case "result" -> "Assessment Result";
            case "home" -> "Dashboard Overview";
            default -> "Workspace";
        };
    }

    /** Removes leading emoji/symbol characters from subclass labels so vector icons take precedence. */
    private static String stripLeadingDecorations(String raw) {
        if (raw == null) {
            return "";
        }
        int idx = 0;
        while (idx < raw.length()) {
            int cp = raw.codePointAt(idx);
            if (Character.isLetterOrDigit(cp)) {
                break;
            }
            idx += Character.charCount(cp);
        }
        String trimmed = raw.substring(idx).trim();
        return trimmed.isEmpty() ? raw.trim() : trimmed;
    }

    private UIUtil.IconType resolveIconForNav(String cardName, String cleanLabel) {
        String key = cardName != null ? cardName.toLowerCase(Locale.ROOT) : "";
        String text = cleanLabel.toLowerCase(Locale.ROOT);
        if (key.equals("home") || text.contains("dashboard")) {
            return UIUtil.IconType.DASHBOARD;
        }
        if (key.equals("users") || text.contains("user")) {
            return UIUtil.IconType.USERS;
        }
        if (text.contains("approval") || (key.equals("quizzes") && currentUser.getRole() == Role.ADMIN)) {
            return UIUtil.IconType.APPROVAL;
        }
        if (key.equals("settings") || text.contains("setting")) {
            return UIUtil.IconType.SETTINGS;
        }
        if (key.equals("reports") || key.equals("results") || text.contains("report") || text.contains("result")) {
            return UIUtil.IconType.REPORTS;
        }
        if (key.equals("create") || text.contains("create")) {
            return UIUtil.IconType.CREATE;
        }
        if (key.equals("questions") || text.contains("question")) {
            return UIUtil.IconType.QUESTIONS;
        }
        if (key.equals("feedback") || text.contains("feedback")) {
            return UIUtil.IconType.FEEDBACK;
        }
        if (key.equals("attempts") || text.contains("attempt") || text.contains("history")) {
            return UIUtil.IconType.HISTORY;
        }
        if (key.equals("performance") || text.contains("performance")) {
            return UIUtil.IconType.ANALYTICS;
        }
        if (key.equals("profile") || text.contains("profile")) {
            return UIUtil.IconType.PROFILE;
        }
        return UIUtil.IconType.QUIZ;
    }
}
