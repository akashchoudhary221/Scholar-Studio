package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizCreator;
import com.quizplatform.model.QuizStatus;
import com.quizplatform.service.QuizService;
import com.quizplatform.service.ResultService;
import com.quizplatform.service.SystemSettingsService;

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
 * Scholar Studio Quiz Creator dashboard workspace.
 * Navigation: Dashboard | Create Quiz | My Quizzes | Manage Questions | Student Results | Feedback Review
 */
public class QuizCreatorDashboard extends DashboardFrame {

    private static final int MAX_RECENT_QUIZZES = 6;

    private final QuizService quizService = new QuizService();
    private final ResultService resultService = new ResultService();
    private final SystemSettingsService settingsService = new SystemSettingsService();

    private final JLabel statTotal = statValue();
    private final JLabel statPending = statValue();
    private final JLabel statApproved = statValue();
    private final JLabel statResults = statValue();

    private final CardLayout catalogContentLayout = new CardLayout();
    private final JPanel catalogContentContainer = new JPanel(catalogContentLayout);
    private final DefaultTableModel recentQuizModel = UIUtil.emptyModel(
            "Title", "Duration", "Marks", "Status");
    private final JTable recentQuizTable = UIUtil.readOnlyTable(recentQuizModel);

    private final JLabel policyPassValue = new JLabel("-");
    private final JLabel policyDurationValue = new JLabel("-");
    private final JLabel policyRuleValue = new JLabel("Draft or Rejected quizzes only");

    private final CreateQuizPanel createPanel;
    private final MyQuizzesPanel myQuizzesPanel;
    private final QuestionManagementPanel questionPanel;
    private final ResultManagementPanel resultsPanel;
    private final FeedbackPanel feedbackPanel;

    public QuizCreatorDashboard(QuizCreator creator) {
        super(creator, "Quiz Creator Studio");

        createPanel = new CreateQuizPanel(this, creator);
        myQuizzesPanel = new MyQuizzesPanel(this, creator);
        questionPanel = new QuestionManagementPanel(this, creator);
        resultsPanel = new ResultManagementPanel(creator);
        feedbackPanel = new FeedbackPanel(creator);

        addCard("home", buildHomePanel());
        addCard("create", createPanel);
        addCard("myquizzes", myQuizzesPanel);
        addCard("questions", questionPanel);
        addCard("results", resultsPanel);
        addCard("feedback", feedbackPanel);

        addSidebarButton(createNavButton("Dashboard", "home"));
        addSidebarButton(createNavButton("Create Quiz", "create"));
        addSidebarButton(createNavButton("My Quizzes", "myquizzes"));
        addSidebarButton(createNavButton("Manage Questions", "questions"));
        addSidebarButton(createNavButton("Student Results", "results"));
        addSidebarButton(createNavButton("Feedback Review", "feedback"));

        showCard("home");
    }

    @Override
    protected void onCardShown(String cardName) {
        switch (cardName) {
            case "home" -> refreshStatistics();
            case "create" -> createPanel.refreshDefaultDurationIfClean();
            case "myquizzes" -> myQuizzesPanel.refreshTable();
            case "questions" -> questionPanel.refreshQuizSelector(true);
            case "results" -> resultsPanel.refreshTable();
            case "feedback" -> feedbackPanel.refreshTable();
            default -> {
            }
        }
    }

    public void openQuestionsFor(int quizId) {
        questionPanel.loadQuiz(quizId);
        showCard("questions");
    }

    public void refreshQuizSelector() {
        questionPanel.refreshQuizSelector();
        myQuizzesPanel.refreshTable();
        refreshStatistics();
    }

    /** Refreshes quiz counts, total marks, and dashboard counters after question edits. */
    public void onQuestionsChanged() {
        questionPanel.refreshQuizSelector(true);
        myQuizzesPanel.refreshTable();
        refreshStatistics();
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
        topStack.add(buildCreatorHero(), BorderLayout.NORTH);
        topStack.add(buildKpiRow(), BorderLayout.CENTER);

        home.add(topStack, BorderLayout.NORTH);
        home.add(buildStudioWorkspace(), BorderLayout.CENTER);
        home.add(buildQuickActionsBar(), BorderLayout.SOUTH);
        return home;
    }

    private JPanel buildCreatorHero() {
        UIUtil.RoundedCardPanel banner = new UIUtil.RoundedCardPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        banner.setAccent(UIUtil.CREATOR_TEAL, UIUtil.AccentPosition.LEFT);
        banner.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        JPanel textCol = new JPanel(new GridBagLayout());
        textCol.setOpaque(false);
        GridBagConstraints tc = new GridBagConstraints();
        tc.gridx = 0;
        tc.weightx = 1.0;
        tc.fill = GridBagConstraints.HORIZONTAL;
        tc.anchor = GridBagConstraints.WEST;

        JLabel tag = UIUtil.kickerLabel("FACULTY AUTHORING STUDIO", UIUtil.CREATOR_TEAL);

        JLabel welcome = new JLabel("Authoring & Evaluation Overview");
        welcome.setFont(UIUtil.titleFont());
        welcome.setForeground(UIUtil.TEXT);

        JLabel sub = UIUtil.mutedLabel("Design quizzes, curate four-choice questions, submit for approval, and mentor learners.");
        sub.setMinimumSize(new Dimension(0, 18));

        tc.gridy = 0;
        tc.insets = new Insets(0, 0, 2, 0);
        textCol.add(tag, tc);
        tc.gridy = 1;
        textCol.add(welcome, tc);
        tc.gridy = 2;
        tc.insets = new Insets(0, 0, 0, 0);
        textCol.add(sub, tc);

        banner.add(textCol, BorderLayout.CENTER);

        JPanel btnWrap = new JPanel(new GridBagLayout());
        btnWrap.setOpaque(false);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, UIUtil.SPACE_SM, 0));
        actions.setOpaque(false);

        JButton createBtn = UIUtil.withIcon(
                UIUtil.tealButton("Create New Quiz"), UIUtil.IconType.CREATE, 14, Color.WHITE);
        createBtn.addActionListener(e -> showCard("create"));

        JButton refreshBtn = UIUtil.withIcon(
                UIUtil.secondaryButton("Refresh"), UIUtil.IconType.REFRESH, 14, UIUtil.TEXT);
        refreshBtn.addActionListener(e -> refreshStatistics());

        actions.add(createBtn);
        actions.add(refreshBtn);
        btnWrap.add(actions);
        banner.add(btnWrap, BorderLayout.EAST);
        return banner;
    }

    private JPanel buildKpiRow() {
        JPanel grid = new JPanel(new GridLayout(1, 4, UIUtil.SPACE_MD, 0));
        grid.setOpaque(false);

        grid.add(UIUtil.metricCard("MY QUIZZES", statTotal, "Created by you", UIUtil.CREATOR_TEAL, UIUtil.IconType.QUIZ));
        grid.add(UIUtil.metricCard("PENDING REVIEW", statPending, "Awaiting approval", UIUtil.WARNING, UIUtil.IconType.APPROVAL));
        grid.add(UIUtil.metricCard("APPROVED LIVE", statApproved, "Active for students", UIUtil.SUCCESS, UIUtil.IconType.CHECK));
        grid.add(UIUtil.metricCard("STUDENT RESULTS", statResults, "Recorded attempts", UIUtil.ACCENT, UIUtil.IconType.REPORTS));

        return grid;
    }

    private JPanel buildStudioWorkspace() {
        JPanel split = new JPanel(new GridBagLayout());
        split.setBackground(UIUtil.BACKGROUND);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1.0;

        gc.gridx = 0;
        gc.weightx = 0.62;
        gc.insets = new Insets(0, 0, 0, UIUtil.SPACE_MD);
        split.add(buildRecentQuizzesSection(), gc);

        gc.gridx = 1;
        gc.weightx = 0.38;
        gc.insets = new Insets(0, 0, 0, 0);
        split.add(buildAuthoringPolicySection(), gc);

        return split;
    }

    private JPanel buildRecentQuizzesSection() {
        UIUtil.RoundedCardPanel section = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        section.setMinimumSize(new Dimension(0, 0));
        section.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        JButton viewAllBtn = UIUtil.compactSecondaryButton("My Quizzes");
        viewAllBtn.addActionListener(e -> showCard("myquizzes"));

        section.add(UIUtil.numberedSectionHeader(
                "01",
                "Recent Quizzes",
                "Latest quizzes & publication status",
                viewAllBtn), BorderLayout.NORTH);

        configureRecentTable();

        JScrollPane scroll = UIUtil.scroll(recentQuizTable);

        JPanel empty = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.QUIZ, 28, UIUtil.TEXT_SUBTLE),
                "No Quizzes Authored Yet",
                "Click 'Create New Quiz' to start building your first assessment.");

        catalogContentContainer.setOpaque(false);
        catalogContentContainer.add(scroll, "table");
        catalogContentContainer.add(empty, "empty");
        catalogContentLayout.show(catalogContentContainer, "empty");

        section.add(catalogContentContainer, BorderLayout.CENTER);
        return section;
    }

    private void configureRecentTable() {
        recentQuizTable.setRowHeight(36);
        TableColumnModel cols = recentQuizTable.getColumnModel();
        cols.getColumn(0).setPreferredWidth(185);

        cols.getColumn(1).setPreferredWidth(68);
        cols.getColumn(1).setCellRenderer(UIUtil.centeredCellRenderer());

        cols.getColumn(2).setPreferredWidth(58);
        cols.getColumn(2).setCellRenderer(UIUtil.centeredCellRenderer());

        cols.getColumn(3).setPreferredWidth(134);
        cols.getColumn(3).setMinWidth(124);
        cols.getColumn(3).setCellRenderer(UIUtil.statusBadgeRenderer());
    }

    private JPanel buildAuthoringPolicySection() {
        UIUtil.RoundedCardPanel section = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        section.setCardBackground(UIUtil.SURFACE_ELEVATED);
        section.setMinimumSize(new Dimension(0, 0));
        section.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        section.add(UIUtil.numberedSectionHeader(
                "02",
                "Studio Rules",
                "Active defaults & lifecycle guard",
                null), BorderLayout.NORTH);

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
        rows.add(buildPolicyRow("PASS THRESHOLD", policyPassValue, true), rc);

        rc.gridy = 1;
        rc.insets = new Insets(0, 0, UIUtil.SPACE_XS, 0);
        rows.add(buildPolicyRow("DEFAULT DURATION", policyDurationValue, true), rc);

        rc.gridy = 2;
        rc.insets = new Insets(0, 0, 0, 0);
        rows.add(buildPolicyRow("EDITING GUARD", policyRuleValue, false), rc);

        JScrollPane rowsScroll = UIUtil.verticalScroll(rows);
        rowsScroll.getViewport().setBackground(UIUtil.SURFACE_ELEVATED);

        section.add(rowsScroll, BorderLayout.CENTER);
        return section;
    }

    private JPanel buildPolicyRow(String labelText, JLabel valueLabel, boolean divider) {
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

        JButton myQuizzesBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("My Quizzes"), UIUtil.IconType.QUIZ, 14, UIUtil.TEXT);
        myQuizzesBtn.addActionListener(e -> showCard("myquizzes"));

        JButton questionsBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Manage Questions"), UIUtil.IconType.QUESTIONS, 14, UIUtil.TEXT);
        questionsBtn.addActionListener(e -> showCard("questions"));

        JButton resultsBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Student Results"), UIUtil.IconType.REPORTS, 14, UIUtil.TEXT);
        resultsBtn.addActionListener(e -> showCard("results"));

        JButton feedbackBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Feedback Review"), UIUtil.IconType.FEEDBACK, 14, UIUtil.TEXT);
        feedbackBtn.addActionListener(e -> showCard("feedback"));

        left.add(myQuizzesBtn);
        left.add(questionsBtn);
        left.add(resultsBtn);
        left.add(feedbackBtn);
        bar.add(left, BorderLayout.CENTER);
        return bar;
    }

    private void refreshStatistics() {
        try {
            QuizCreator creator = (QuizCreator) currentUser;
            List<Quiz> creatorQuizzes = quizService.getQuizzesByCreator(creator.getId());
            statTotal.setText(String.valueOf(creatorQuizzes.size()));
            statPending.setText(String.valueOf(
                    creatorQuizzes.stream().filter(q -> q.getStatus() == QuizStatus.PENDING_APPROVAL).count()));
            statApproved.setText(String.valueOf(
                    creatorQuizzes.stream().filter(Quiz::isApproved).count()));
            statResults.setText(String.valueOf(
                    resultService.getResultsForCreator(creator.getId()).size()));

            recentQuizModel.setRowCount(0);
            int limit = Math.min(MAX_RECENT_QUIZZES, creatorQuizzes.size());
            for (int i = 0; i < limit; i++) {
                Quiz q = creatorQuizzes.get(i);
                recentQuizModel.addRow(new Object[]{
                        q.getTitle(),
                        q.getDurationMinutes() + " min",
                        q.getTotalMarks() + " pts",
                        q.getStatus() == null ? "Draft" : q.getStatus().getLabel()
                });
            }
            catalogContentLayout.show(catalogContentContainer, creatorQuizzes.isEmpty() ? "empty" : "table");

            policyPassValue.setText(SystemSettingsService.formatPercentage(resultService.getPassPercentage()) + "% pass mark");
            policyDurationValue.setText(settingsService.getDefaultDurationMinutesOrDefault() + " minutes");
            setStatus("Creator metrics updated");
        } catch (DatabaseException e) {
            UIUtil.error(this, "Could not load statistics:\n" + e.getMessage());
        }
    }
}
