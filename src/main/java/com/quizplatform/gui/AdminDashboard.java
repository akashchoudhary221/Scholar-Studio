package com.quizplatform.gui;

import com.quizplatform.dao.AttemptDAO;
import com.quizplatform.dao.impl.AttemptDAOImpl;
import com.quizplatform.exception.DatabaseException;
import com.quizplatform.model.Admin;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizStatus;
import com.quizplatform.service.QuizService;
import com.quizplatform.service.ResultService;
import com.quizplatform.service.SystemSettingsService;
import com.quizplatform.service.UserService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumnModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.List;

/**
 * Scholar Studio administrator governance dashboard.
 * Navigation: Dashboard | User Management | Quiz Approval | System Settings | Platform Reports
 */
public class AdminDashboard extends DashboardFrame {

    private static final int MAX_PENDING_ROWS = 6;

    private final UserService userService = new UserService();
    private final QuizService quizService = new QuizService();
    private final ResultService resultService = new ResultService();
    private final AttemptDAO attemptDAO = new AttemptDAOImpl();
    private final SystemSettingsService settingsService = new SystemSettingsService();

    private final JLabel statUsers = statValue();
    private final JLabel statQuizzes = statValue();
    private final JLabel statPending = statValue();
    private final JLabel statApproved = statValue();
    private final JLabel statAttempts = statValue();

    private final CardLayout pendingContentLayout = new CardLayout();
    private final JPanel pendingContentContainer = new JPanel(pendingContentLayout);
    private final DefaultTableModel pendingTableModel = UIUtil.emptyModel(
            "ID", "Quiz Title", "Author", "Duration", "Marks");
    private final JTable pendingTable = UIUtil.readOnlyTable(pendingTableModel);

    private final JLabel snapshotPassValue = new JLabel("-");
    private final JLabel snapshotTimerValue = new JLabel("-");
    private final JLabel snapshotDurationValue = new JLabel("-");

    private final UserManagementPanel userPanel;
    private final QuizManagementPanel quizPanel;
    private final SystemSettingsPanel settingsPanel;
    private final ResultManagementPanel reportsPanel;

    public AdminDashboard(Admin admin) {
        super(admin, "Admin Administration Suite");

        userPanel = new UserManagementPanel(admin.getId());
        quizPanel = new QuizManagementPanel();
        settingsPanel = new SystemSettingsPanel();
        reportsPanel = new ResultManagementPanel(admin);

        addCard("home", buildHomePanel());
        addCard("users", userPanel);
        addCard("quizzes", quizPanel);
        addCard("settings", settingsPanel);
        addCard("reports", reportsPanel);

        addSidebarButton(createNavButton("Dashboard", "home"));
        addSidebarButton(createNavButton("User Management", "users"));
        addSidebarButton(createNavButton("Quiz Approval", "quizzes"));
        addSidebarButton(createNavButton("System Settings", "settings"));
        addSidebarButton(createNavButton("Platform Reports", "reports"));

        showCard("home");
    }

    @Override
    protected void onCardShown(String cardName) {
        switch (cardName) {
            case "home" -> refreshStatistics();
            case "users" -> userPanel.refreshTable();
            case "quizzes" -> quizPanel.refreshTable();
            case "settings" -> settingsPanel.refreshTable();
            case "reports" -> reportsPanel.refreshTable();
            default -> {
            }
        }
    }

    private JLabel statValue() {
        JLabel label = new JLabel("-");
        label.setFont(UIUtil.kpiFont());
        label.setForeground(UIUtil.TEXT);
        return label;
    }

    private JPanel buildHomePanel() {
        JPanel home = new JPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        home.setBackground(UIUtil.BACKGROUND);
        home.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        JPanel topStack = new JPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        topStack.setBackground(UIUtil.BACKGROUND);
        topStack.add(buildGovernanceHero(), BorderLayout.NORTH);
        topStack.add(buildKpiRow(), BorderLayout.CENTER);

        home.add(topStack, BorderLayout.NORTH);
        home.add(buildOperationsSplit(), BorderLayout.CENTER);
        home.add(buildQuickActionsBar(), BorderLayout.SOUTH);
        return home;
    }

    private JPanel buildGovernanceHero() {
        UIUtil.RoundedCardPanel banner = new UIUtil.RoundedCardPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        banner.setAccent(UIUtil.ADMIN_INDIGO, UIUtil.AccentPosition.LEFT);
        banner.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        JPanel textCol = new JPanel(new GridBagLayout());
        textCol.setOpaque(false);
        GridBagConstraints tc = new GridBagConstraints();
        tc.gridx = 0;
        tc.weightx = 1.0;
        tc.fill = GridBagConstraints.HORIZONTAL;
        tc.anchor = GridBagConstraints.WEST;

        JLabel tag = UIUtil.kickerLabel("ADMINISTRATION & GOVERNANCE SUITE", UIUtil.ADMIN_INDIGO);

        JLabel title = new JLabel("Platform Governance");
        title.setFont(UIUtil.titleFont());
        title.setForeground(UIUtil.TEXT);

        JLabel sub = UIUtil.mutedLabel("Manage user roles, audit submitted quizzes, and configure global platform defaults.");
        sub.setMinimumSize(new Dimension(0, 18));

        tc.gridy = 0;
        tc.insets = new Insets(0, 0, 2, 0);
        textCol.add(tag, tc);
        tc.gridy = 1;
        textCol.add(title, tc);
        tc.gridy = 2;
        tc.insets = new Insets(0, 0, 0, 0);
        textCol.add(sub, tc);

        banner.add(textCol, BorderLayout.CENTER);

        JPanel actionsWrap = new JPanel(new GridBagLayout());
        actionsWrap.setOpaque(false);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, UIUtil.SPACE_SM, 0));
        actions.setOpaque(false);

        JButton reviewQueueBtn = UIUtil.withIcon(
                UIUtil.indigoButton("Review Approvals"), UIUtil.IconType.APPROVAL, 14, Color.WHITE);
        reviewQueueBtn.addActionListener(e -> showCard("quizzes"));

        JButton refreshBtn = UIUtil.withIcon(
                UIUtil.secondaryButton("Refresh"), UIUtil.IconType.REFRESH, 14, UIUtil.TEXT);
        refreshBtn.addActionListener(e -> refreshStatistics());

        actions.add(reviewQueueBtn);
        actions.add(refreshBtn);
        actionsWrap.add(actions);
        banner.add(actionsWrap, BorderLayout.EAST);

        return banner;
    }

    private JPanel buildKpiRow() {
        JPanel grid = new JPanel(new GridLayout(1, 5, UIUtil.SPACE_MD, 0));
        grid.setOpaque(false);

        grid.add(UIUtil.metricCard("USERS", statUsers, "All accounts", UIUtil.ADMIN_INDIGO, UIUtil.IconType.USERS));
        grid.add(UIUtil.metricCard("QUIZZES", statQuizzes, "Total catalog", UIUtil.ACCENT, UIUtil.IconType.QUIZ));
        grid.add(UIUtil.metricCard("PENDING", statPending, "Awaiting review", UIUtil.WARNING, UIUtil.IconType.APPROVAL));
        grid.add(UIUtil.metricCard("APPROVED", statApproved, "Live for students", UIUtil.SUCCESS, UIUtil.IconType.CHECK));
        grid.add(UIUtil.metricCard("ATTEMPTS", statAttempts, "Recorded runs", UIUtil.INFO, UIUtil.IconType.REPORTS));

        return grid;
    }

    private JPanel buildOperationsSplit() {
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setBackground(UIUtil.BACKGROUND);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1.0;

        gc.gridx = 0;
        gc.weightx = 0.62;
        gc.insets = new Insets(0, 0, 0, UIUtil.SPACE_MD);
        grid.add(buildPendingQueueSection(), gc);

        gc.gridx = 1;
        gc.weightx = 0.38;
        gc.insets = new Insets(0, 0, 0, 0);
        grid.add(buildSystemSnapshotSection(), gc);

        return grid;
    }

    private JPanel buildPendingQueueSection() {
        UIUtil.RoundedCardPanel section = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        section.setMinimumSize(new Dimension(0, 0));
        section.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        JButton openAllBtn = UIUtil.compactSecondaryButton("Open Queue");
        openAllBtn.addActionListener(e -> showCard("quizzes"));

        section.add(UIUtil.numberedSectionHeader(
                "01",
                "Pending Approval Queue",
                "Creator submissions awaiting administrator review",
                openAllBtn), BorderLayout.NORTH);

        configurePendingTable();

        JScrollPane tableScroll = UIUtil.scroll(pendingTable);

        JPanel emptyPanel = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.APPROVAL, 28, UIUtil.SUCCESS),
                "Approval Queue Clear",
                "All submitted quizzes have been reviewed.");
        emptyPanel.setBorder(BorderFactory.createEmptyBorder(UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD));

        pendingContentContainer.setOpaque(false);
        pendingContentContainer.add(tableScroll, "table");
        pendingContentContainer.add(emptyPanel, "empty");
        pendingContentLayout.show(pendingContentContainer, "empty");

        section.add(pendingContentContainer, BorderLayout.CENTER);
        return section;
    }

    private void configurePendingTable() {
        pendingTable.setRowHeight(36);
        TableColumnModel cols = pendingTable.getColumnModel();
        cols.getColumn(0).setPreferredWidth(54);
        cols.getColumn(0).setMaxWidth(64);
        cols.getColumn(0).setCellRenderer(UIUtil.monoCellRenderer());

        cols.getColumn(1).setPreferredWidth(210);
        cols.getColumn(2).setPreferredWidth(130);

        cols.getColumn(3).setPreferredWidth(76);
        cols.getColumn(3).setCellRenderer(UIUtil.centeredCellRenderer());

        cols.getColumn(4).setPreferredWidth(64);
        cols.getColumn(4).setCellRenderer(UIUtil.centeredCellRenderer());
    }

    private JPanel buildSystemSnapshotSection() {
        UIUtil.RoundedCardPanel section = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        section.setCardBackground(UIUtil.SURFACE_ELEVATED);
        section.setMinimumSize(new Dimension(0, 0));
        section.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        JButton editSettingsBtn = UIUtil.compactSecondaryButton("Edit");
        editSettingsBtn.addActionListener(e -> showCard("settings"));

        section.add(UIUtil.numberedSectionHeader(
                "02",
                "Config",
                "Global platform defaults",
                editSettingsBtn), BorderLayout.NORTH);

        JPanel rows = new UIUtil.ViewportWidthPanel();
        rows.setLayout(new GridBagLayout());
        rows.setBackground(UIUtil.SURFACE_ELEVATED);
        GridBagConstraints rc = new GridBagConstraints();
        rc.gridx = 0;
        rc.weightx = 1.0;
        rc.fill = GridBagConstraints.HORIZONTAL;
        rc.anchor = GridBagConstraints.NORTHWEST;

        rc.gridy = 0;
        rc.insets = new Insets(0, 0, UIUtil.SPACE_XS, 0);
        rows.add(buildSnapshotRow("PASS THRESHOLD", snapshotPassValue, true), rc);

        rc.gridy = 1;
        rc.insets = new Insets(0, 0, UIUtil.SPACE_XS, 0);
        rows.add(buildSnapshotRow("GLOBAL TIMER MODE", snapshotTimerValue, true), rc);

        rc.gridy = 2;
        rc.insets = new Insets(0, 0, 0, 0);
        rows.add(buildSnapshotRow("DEFAULT QUIZ DURATION", snapshotDurationValue, false), rc);

        JScrollPane rowsScroll = UIUtil.verticalScroll(rows);
        rowsScroll.getViewport().setBackground(UIUtil.SURFACE_ELEVATED);

        section.add(rowsScroll, BorderLayout.CENTER);
        return section;
    }

    private JPanel buildSnapshotRow(String labelText, JLabel valueLabel, boolean divider) {
        JPanel row = new JPanel(new BorderLayout(0, 2));
        row.setBackground(UIUtil.SURFACE_ELEVATED);
        row.setBorder(divider
                ? BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, UIUtil.BORDER),
                        BorderFactory.createEmptyBorder(0, 0, UIUtil.SPACE_XS, 0))
                : BorderFactory.createEmptyBorder(0, 0, 0, 0));

        JLabel key = new JLabel(labelText);
        key.setFont(UIUtil.smallBoldFont());
        key.setForeground(UIUtil.TEXT_MUTED);

        valueLabel.setFont(UIUtil.labelFont());
        valueLabel.setForeground(UIUtil.TEXT);
        valueLabel.setMinimumSize(new Dimension(0, 18));

        row.add(key, BorderLayout.NORTH);
        row.add(valueLabel, BorderLayout.CENTER);
        return row;
    }

    private JPanel buildQuickActionsBar() {
        UIUtil.RoundedCardPanel bar = new UIUtil.RoundedCardPanel(new BorderLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_SM, UIUtil.SPACE_MD, UIUtil.SPACE_SM, UIUtil.SPACE_MD));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        left.setOpaque(false);

        JButton usersBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Manage Users"), UIUtil.IconType.USERS, 14, UIUtil.TEXT);
        usersBtn.addActionListener(e -> showCard("users"));

        JButton approvalsBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Quiz Approvals"), UIUtil.IconType.APPROVAL, 14, UIUtil.TEXT);
        approvalsBtn.addActionListener(e -> showCard("quizzes"));

        JButton settingsBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("System Settings"), UIUtil.IconType.SETTINGS, 14, UIUtil.TEXT);
        settingsBtn.addActionListener(e -> showCard("settings"));

        JButton reportsBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Platform Reports"), UIUtil.IconType.REPORTS, 14, UIUtil.TEXT);
        reportsBtn.addActionListener(e -> showCard("reports"));

        left.add(usersBtn);
        left.add(approvalsBtn);
        left.add(settingsBtn);
        left.add(reportsBtn);
        bar.add(left, BorderLayout.CENTER);
        return bar;
    }

    /** Loads all dashboard counters, pending queue, and settings snapshot via services/DAOs. */
    public void refreshStatistics() {
        try {
            var allUsers = userService.getAllUsers();
            var allQuizzes = quizService.getAllQuizzes();
            List<Quiz> pendingList = quizService.getQuizzesByStatus(QuizStatus.PENDING_APPROVAL.name());
            long approvedCount = allQuizzes.stream().filter(Quiz::isApproved).count();

            statUsers.setText(String.valueOf(allUsers.size()));
            statQuizzes.setText(String.valueOf(allQuizzes.size()));
            statPending.setText(String.valueOf(pendingList.size()));
            statApproved.setText(String.valueOf(approvedCount));
            statAttempts.setText(String.valueOf(attemptDAO.countAllAttempts()));

            pendingTableModel.setRowCount(0);
            int limit = Math.min(MAX_PENDING_ROWS, pendingList.size());
            for (int i = 0; i < limit; i++) {
                Quiz q = pendingList.get(i);
                pendingTableModel.addRow(new Object[]{
                        "#" + q.getId(),
                        q.getTitle(),
                        q.getCreatorName() == null ? "Faculty" : q.getCreatorName(),
                        q.getDurationMinutes() + " min",
                        q.getTotalMarks() + " pts"
                });
            }
            pendingContentLayout.show(pendingContentContainer, pendingList.isEmpty() ? "empty" : "table");

            snapshotPassValue.setText(SystemSettingsService.formatPercentage(resultService.getPassPercentage()) + "% minimum score");
            boolean timerEnabled = settingsService.isTimerEnabled();
            snapshotTimerValue.setText(timerEnabled ? "Enabled (countdown active)" : "Disabled (untimed mode)");
            snapshotTimerValue.setForeground(timerEnabled ? UIUtil.SUCCESS_TEXT : UIUtil.WARNING_TEXT);
            snapshotDurationValue.setText(settingsService.getDefaultDurationMinutesOrDefault() + " minutes");

            setStatus("Platform metrics updated");
        } catch (DatabaseException e) {
            UIUtil.error(this, "Could not load statistics:\n" + e.getMessage());
        }
    }
}
