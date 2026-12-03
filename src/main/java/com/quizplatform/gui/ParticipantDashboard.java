package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.model.Answer;
import com.quizplatform.model.Participant;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.Result;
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
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Scholar Studio 2.0 participant dashboard ("Participant Learning Desk").
 * Navigation cards:
 * home | quizzes | attempt | result | attempts | performance | profile
 */
public class ParticipantDashboard extends DashboardFrame {

    private static final int MAX_RECENT_ROWS = 5;

    private final Participant participant;
    private final QuizService quizService = new QuizService();
    private final ResultService resultService = new ResultService();

    private final QuizSelectionPanel quizSelectionPanel;
    private final QuizAttemptPanel attemptPanel;
    private final ResultPanel resultPanel;
    private final PerformanceHistoryPanel historyPanel;
    private final PerformancePanel performancePanel;
    private final ProfilePanel profilePanel;

    private final JLabel statQuizzes = statValue();
    private final JLabel statAttempts = statValue();
    private final JLabel statAverage = statValue();
    private final JLabel statBest = statValue();

    private final CardLayout recentContentLayout = new CardLayout();
    private final JPanel recentContentContainer = new JPanel(recentContentLayout);
    private final DefaultTableModel recentTableModel = UIUtil.emptyModel(
            "Quiz Title", "Marks", "Score", "Time");
    private final JTable recentTable = UIUtil.readOnlyTable(recentTableModel);
    private final List<Result> displayedRecentResults = new ArrayList<>();

    private final JLabel snapshotCatalogValue = new JLabel("-");
    private final JLabel snapshotLatestValue = new JLabel("No attempts yet");
    private final JLabel snapshotPassValue = new JLabel("-");

    private JLabel welcomeLabel;

    public ParticipantDashboard(Participant participant) {
        super(participant, "Participant Learning Portal");
        this.participant = participant;

        quizSelectionPanel = new QuizSelectionPanel(this, participant);
        attemptPanel = new QuizAttemptPanel(this, participant);
        resultPanel = new ResultPanel(this);
        historyPanel = new PerformanceHistoryPanel(this, participant);
        performancePanel = new PerformancePanel(participant);
        profilePanel = new ProfilePanel(this, participant);

        addCard("home", buildHomePanel());
        addCard("quizzes", quizSelectionPanel);
        addCard("attempt", attemptPanel);
        addCard("result", resultPanel);
        addCard("attempts", historyPanel);
        addCard("performance", performancePanel);
        addCard("profile", profilePanel);

        addSidebarButton(createNavButton("Dashboard", "home"));
        addSidebarButton(createNavButton("Available Quizzes", "quizzes"));
        addSidebarButton(createNavButton("My Attempts", "attempts"));
        addSidebarButton(createNavButton("Performance Analysis", "performance"));
        addSidebarButton(createNavButton("Student Profile", "profile"));

        showCard("home");
    }

    public void startQuiz(Quiz quiz) {
        if (attemptPanel.prepareQuiz(quiz)) {
            showCard("attempt");
        }
    }

    @Override
    protected boolean canLeaveCurrentView(String actionDescription) {
        if ("attempt".equals(getCurrentActiveCard()) && attemptPanel.isAttemptInProgress()) {
            boolean leave = UIUtil.confirm(this,
                    "A timed quiz is currently in progress.\n"
                            + "If you " + actionDescription + ", your current attempt will be abandoned and the timer will stop.\n\n"
                            + "Do you want to leave the quiz?");
            if (!leave) {
                return false;
            }
            attemptPanel.cancelActiveAttempt();
        }
        return true;
    }

    @Override
    protected void onClosingOrLogout() {
        attemptPanel.cancelActiveAttempt();
    }

    @Override
    protected void onCardShown(String cardName) {
        switch (cardName) {
            case "home" -> refreshStatistics();
            case "quizzes" -> quizSelectionPanel.refreshTable();
            case "attempts" -> historyPanel.refreshTable();
            case "performance" -> performancePanel.refresh();
            default -> {
            }
        }
    }

    public void showResult(Result result, Quiz quiz, List<Question> questions, Map<Integer, Long> selected) {
        resultPanel.showResult(result, quiz, questions, selected);
        showCard("result");
    }

    public void openHistoryDetail(Result result) {
        try {
            Quiz quiz = quizService.getQuizById(result.getQuizId());
            List<Question> questions = quizService.getQuestionsForQuiz(result.getQuizId());
            List<Answer> storedAnswers = resultService.getAnswersByAttempt(result.getAttemptId());
            Map<Integer, Long> selected = new HashMap<>();
            for (Answer answer : storedAnswers) {
                selected.put(answer.getQuestionId(), answer.getSelectedOptionId());
            }
            resultPanel.showResult(result, quiz, questions, selected);
            showCard("result");
        } catch (DatabaseException e) {
            UIUtil.error(this, "Could not load attempt details:\n" + e.getMessage());
        }
    }

    public void refreshStatistics() {
        try {
            List<Quiz> approvedQuizzes = quizService.getApprovedQuizzes();
            List<Result> history = resultService.getHistory(participant.getId());

            int available = approvedQuizzes.size();
            double average = history.stream().mapToDouble(Result::getPercentage).average().orElse(0);
            double best = history.stream().mapToDouble(Result::getPercentage).max().orElse(0);

            statQuizzes.setText(String.valueOf(available));
            statAttempts.setText(String.valueOf(history.size()));
            statAverage.setText(String.format("%.1f%%", average));
            statBest.setText(String.format("%.1f%%", best));

            updateRecentAttemptsView(history);
            updateLearningSnapshot(approvedQuizzes, history);
            setStatus("Ready");
        } catch (DatabaseException e) {
            setStatus("Statistics unavailable: " + e.getMessage());
        }
    }

    private void updateRecentAttemptsView(List<Result> history) {
        recentTableModel.setRowCount(0);
        displayedRecentResults.clear();

        if (history == null || history.isEmpty()) {
            recentContentLayout.show(recentContentContainer, "empty");
            return;
        }

        int limit = Math.min(MAX_RECENT_ROWS, history.size());
        for (int i = 0; i < limit; i++) {
            Result result = history.get(i);
            displayedRecentResults.add(result);
            recentTableModel.addRow(new Object[]{
                    result.getQuizTitle(),
                    result.getObtainedMarks() + " / " + result.getTotalMarks(),
                    String.format("%.1f%%", result.getPercentage()),
                    result.getFormattedTimeTaken()
            });
        }
        recentContentLayout.show(recentContentContainer, "table");
    }

    private void updateLearningSnapshot(List<Quiz> approvedQuizzes, List<Result> history) {
        int quizCount = approvedQuizzes == null ? 0 : approvedQuizzes.size();
        if (quizCount == 0) {
            snapshotCatalogValue.setText("No approved quizzes yet");
            snapshotCatalogValue.setForeground(UIUtil.TEXT_SECONDARY);
        } else {
            int totalDuration = approvedQuizzes.stream().mapToInt(Quiz::getDurationMinutes).sum();
            snapshotCatalogValue.setText(quizCount + (quizCount == 1 ? " quiz" : " quizzes")
                    + " ready (" + totalDuration + " min total)");
            snapshotCatalogValue.setForeground(UIUtil.TEXT);
        }

        if (history == null || history.isEmpty()) {
            snapshotLatestValue.setText("No attempts recorded yet");
            snapshotLatestValue.setForeground(UIUtil.TEXT_SECONDARY);
            snapshotPassValue.setText("Pending first evaluation");
            snapshotPassValue.setForeground(UIUtil.TEXT_SECONDARY);
        } else {
            Result latest = history.get(0);
            String title = latest.getQuizTitle() != null ? latest.getQuizTitle() : "Quiz";
            snapshotLatestValue.setText(title + " (" + String.format("%.1f%%", latest.getPercentage()) + ")");
            snapshotLatestValue.setForeground(latest.isPassed() ? UIUtil.SUCCESS_TEXT : UIUtil.TEXT);

            double passThreshold = resultService.getPassPercentage();
            long passedCount = history.stream().filter(r -> r.isPassed(passThreshold)).count();
            snapshotPassValue.setText(passedCount + " of " + history.size() + " passed (>= "
                    + SystemSettingsService.formatPercentage(passThreshold) + "%)");
            snapshotPassValue.setForeground(UIUtil.TEXT);
        }
    }

    private JLabel statValue() {
        JLabel label = new JLabel("-");
        label.setFont(UIUtil.kpiFont());
        label.setForeground(UIUtil.TEXT);
        return label;
    }

    private JPanel buildHomePanel() {
        JPanel home = new JPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        home.setBackground(UIUtil.BACKGROUND);
        home.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        JPanel topStack = new JPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        topStack.setOpaque(false);
        topStack.add(buildWelcomeHero(), BorderLayout.NORTH);
        topStack.add(buildKpiRow(), BorderLayout.CENTER);

        home.add(topStack, BorderLayout.NORTH);
        home.add(buildLearningDeskGrid(), BorderLayout.CENTER);
        home.add(buildQuickActionsBar(), BorderLayout.SOUTH);
        return home;
    }

    private JPanel buildWelcomeHero() {
        UIUtil.RoundedCardPanel banner = new UIUtil.RoundedCardPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        banner.setAccent(UIUtil.ACCENT, UIUtil.AccentPosition.LEFT);
        banner.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        JPanel textCol = new JPanel(new GridBagLayout());
        textCol.setOpaque(false);
        GridBagConstraints tc = new GridBagConstraints();
        tc.gridx = 0;
        tc.weightx = 1.0;
        tc.fill = GridBagConstraints.HORIZONTAL;
        tc.anchor = GridBagConstraints.WEST;

        JLabel deskTag = UIUtil.kickerLabel("PARTICIPANT LEARNING DESK", UIUtil.ACCENT);

        welcomeLabel = new JLabel("Welcome back, " + participant.getName());
        welcomeLabel.setFont(UIUtil.titleFont());
        welcomeLabel.setForeground(UIUtil.TEXT);

        JLabel subtitle = UIUtil.mutedLabel("Timed evaluations, instant scoring, and detailed answer rationales.");
        subtitle.setMinimumSize(new Dimension(0, 18));

        tc.gridy = 0;
        tc.insets = new Insets(0, 0, 2, 0);
        textCol.add(deskTag, tc);

        tc.gridy = 1;
        tc.insets = new Insets(0, 0, 2, 0);
        textCol.add(welcomeLabel, tc);

        tc.gridy = 2;
        tc.insets = new Insets(0, 0, 0, 0);
        textCol.add(subtitle, tc);

        banner.add(textCol, BorderLayout.CENTER);

        JPanel actionWrap = new JPanel(new GridBagLayout());
        actionWrap.setOpaque(false);

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, UIUtil.SPACE_SM, 0));
        actionRow.setOpaque(false);

        JButton takeQuizBtn = UIUtil.withIcon(UIUtil.primaryButton("Take a Quiz"), UIUtil.IconType.QUIZ, 15, Color.WHITE);
        takeQuizBtn.addActionListener(e -> showCard("quizzes"));

        JButton refreshBtn = UIUtil.withIcon(UIUtil.secondaryButton("Refresh"), UIUtil.IconType.REFRESH, 14, UIUtil.TEXT);
        refreshBtn.addActionListener(e -> refreshStatistics());

        actionRow.add(takeQuizBtn);
        actionRow.add(refreshBtn);
        actionWrap.add(actionRow);

        banner.add(actionWrap, BorderLayout.EAST);
        return banner;
    }

    private JPanel buildKpiRow() {
        JPanel grid = new JPanel(new GridLayout(1, 4, UIUtil.SPACE_MD, UIUtil.SPACE_MD));
        grid.setOpaque(false);

        grid.add(UIUtil.metricCard("AVAILABLE QUIZZES", statQuizzes, "Approved & ready", UIUtil.PRIMARY, UIUtil.IconType.QUIZ));
        grid.add(UIUtil.metricCard("MY ATTEMPTS", statAttempts, "Completed sessions", UIUtil.ACCENT, UIUtil.IconType.HISTORY));
        grid.add(UIUtil.metricCard("AVERAGE SCORE", statAverage, "Mean percentage", UIUtil.WARNING, UIUtil.IconType.ANALYTICS));
        grid.add(UIUtil.metricCard("BEST SCORE", statBest, "Personal record", UIUtil.SUCCESS, UIUtil.IconType.SPARK));

        return grid;
    }

    private JPanel buildLearningDeskGrid() {
        JPanel desk = new JPanel(new GridBagLayout());
        desk.setOpaque(false);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1.0;

        gc.gridx = 0;
        gc.weightx = 0.60;
        gc.insets = new Insets(0, 0, 0, UIUtil.SPACE_MD);
        desk.add(buildRecentAttemptsSection(), gc);

        gc.gridx = 1;
        gc.weightx = 0.40;
        gc.insets = new Insets(0, 0, 0, 0);
        desk.add(buildSnapshotSection(), gc);

        return desk;
    }

    private JPanel buildRecentAttemptsSection() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setMinimumSize(new Dimension(0, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        JButton allHistoryBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("View All"), UIUtil.IconType.HISTORY, 13, UIUtil.TEXT);
        allHistoryBtn.addActionListener(e -> showCard("attempts"));

        card.add(UIUtil.numberedSectionHeader(
                "01",
                "Recent Attempts",
                "Latest completed evaluations",
                allHistoryBtn), BorderLayout.NORTH);

        configureRecentTable();
        JScrollPane tableScroll = UIUtil.scroll(recentTable);

        JPanel tableView = new JPanel(new BorderLayout(0, UIUtil.SPACE_XS));
        tableView.setOpaque(false);
        tableView.add(tableScroll, BorderLayout.CENTER);
        tableView.add(UIUtil.mutedLabel("Double-click a row to open full answer breakdown."), BorderLayout.SOUTH);

        JPanel emptyView = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.HISTORY, 24, UIUtil.TEXT_SUBTLE),
                "No completed attempts yet",
                "Select an approved quiz to see your scores and answer review here.");

        recentContentContainer.setOpaque(false);
        recentContentContainer.add(tableView, "table");
        recentContentContainer.add(emptyView, "empty");
        recentContentLayout.show(recentContentContainer, "empty");

        card.add(recentContentContainer, BorderLayout.CENTER);
        return card;
    }

    private void configureRecentTable() {
        recentTable.setRowHeight(36);
        TableColumnModel columns = recentTable.getColumnModel();
        columns.getColumn(0).setPreferredWidth(180);
        columns.getColumn(1).setPreferredWidth(70);
        columns.getColumn(2).setPreferredWidth(85);
        columns.getColumn(3).setPreferredWidth(65);
        columns.getColumn(2).setCellRenderer(UIUtil.percentageBadgeRenderer(60.0));

        recentTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && recentTable.getSelectedRow() >= 0) {
                    int row = recentTable.getSelectedRow();
                    if (row < displayedRecentResults.size()) {
                        openHistoryDetail(displayedRecentResults.get(row));
                    }
                }
            }
        });
    }

    private JPanel buildSnapshotSection() {
        UIUtil.RoundedCardPanel section = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        section.setCardBackground(UIUtil.SURFACE_ELEVATED);
        section.setMinimumSize(new Dimension(0, 0));
        section.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        section.add(UIUtil.numberedSectionHeader(
                "02",
                "Learning Snapshot",
                "Live readiness & evaluation pace",
                null), BorderLayout.NORTH);

        JPanel rows = new UIUtil.ViewportWidthPanel();
        rows.setLayout(new GridBagLayout());
        rows.setOpaque(false);
        GridBagConstraints rc = new GridBagConstraints();
        rc.gridx = 0;
        rc.weightx = 1.0;
        rc.fill = GridBagConstraints.HORIZONTAL;
        rc.anchor = GridBagConstraints.NORTHWEST;

        rc.gridy = 0;
        rc.insets = new Insets(2, 0, UIUtil.SPACE_SM, 0);
        rows.add(buildSnapshotRow("QUIZ CATALOG", snapshotCatalogValue), rc);

        rc.gridy = 1;
        rc.insets = new Insets(0, 0, UIUtil.SPACE_SM, 0);
        rows.add(buildSnapshotRow("LATEST EVALUATION", snapshotLatestValue), rc);

        rc.gridy = 2;
        rc.insets = new Insets(0, 0, 0, 0);
        rows.add(buildSnapshotRow("PASS THRESHOLD", snapshotPassValue), rc);

        JScrollPane snapshotScroll = new JScrollPane(
                rows,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        snapshotScroll.setBorder(null);
        snapshotScroll.getViewport().setBackground(UIUtil.SURFACE_ELEVATED);

        section.add(snapshotScroll, BorderLayout.CENTER);
        return section;
    }

    private JPanel buildSnapshotRow(String labelText, JLabel valueLabel) {
        JPanel row = new JPanel(new BorderLayout(0, 2));
        row.setOpaque(false);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UIUtil.BORDER),
                BorderFactory.createEmptyBorder(0, 0, UIUtil.SPACE_SM, 0)));

        JLabel caption = UIUtil.kickerLabel(labelText, UIUtil.TEXT_SECONDARY);
        valueLabel.setFont(UIUtil.boldFont());
        valueLabel.setForeground(UIUtil.TEXT);

        row.add(caption, BorderLayout.NORTH);
        row.add(valueLabel, BorderLayout.CENTER);
        return row;
    }

    private JPanel buildQuickActionsBar() {
        UIUtil.RoundedCardPanel bar = new UIUtil.RoundedCardPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        bar.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_SM, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG));

        JPanel leftActions = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        leftActions.setOpaque(false);

        JButton quizzesBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Available Quizzes"), UIUtil.IconType.QUIZ, 14, UIUtil.TEXT);
        quizzesBtn.addActionListener(e -> showCard("quizzes"));

        JButton attemptsBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("My Attempts"), UIUtil.IconType.HISTORY, 14, UIUtil.TEXT);
        attemptsBtn.addActionListener(e -> showCard("attempts"));

        JButton performanceBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Performance Analysis"), UIUtil.IconType.ANALYTICS, 14, UIUtil.TEXT);
        performanceBtn.addActionListener(e -> showCard("performance"));

        JButton profileBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Student Profile"), UIUtil.IconType.PROFILE, 14, UIUtil.TEXT);
        profileBtn.addActionListener(e -> showCard("profile"));

        leftActions.add(quizzesBtn);
        leftActions.add(attemptsBtn);
        leftActions.add(performanceBtn);
        leftActions.add(profileBtn);

        bar.add(leftActions, BorderLayout.CENTER);
        return bar;
    }

    @Override
    public void updateProfileHeader(String newName) {
        super.updateProfileHeader(newName);
        if (welcomeLabel != null && newName != null) {
            welcomeLabel.setText("Welcome back, " + newName);
        }
    }

    public Participant getParticipant() {
        return participant;
    }
}
