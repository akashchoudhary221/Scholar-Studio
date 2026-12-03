package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.exception.TimeExpiredException;
import com.quizplatform.model.Answer;
import com.quizplatform.model.Option;
import com.quizplatform.model.Participant;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.Result;
import com.quizplatform.service.QuizService;
import com.quizplatform.service.ResultService;
import com.quizplatform.timer.QuizTimer;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Scholar Studio 2.0 Signature Quiz Attempt Screen.
 *
 * Layout:
 *  NORTH  -> Sticky header card with Quiz Title, progress bar, and Marigold/Red pill countdown timer
 *  CENTER -> Split workspace (70% Left Question Card with A-D OptionCardButtons & action bar | 30% Right Question Navigator with QuestionNavTiles & Submit Quiz CTA)
 *
 * Preserves all QuizTimer, sessionId invalidation, submissionToken idempotency,
 * confirm/timeout race handling, and QuizSubmissionFlowTest hooks.
 */
public class QuizAttemptPanel extends JPanel {

    private final ParticipantDashboard dashboard;
    private final Participant participant;
    private final QuizService quizService = new QuizService();
    private final ResultService resultService;

    // ---- Attempt state (preserved invariants) ----
    private Quiz currentQuiz;
    private List<Question> questions = new ArrayList<>();
    private final Map<Integer, Long> selectedAnswers = new HashMap<>(); // questionId -> optionId
    private int currentIndex;
    private volatile boolean attemptActive;
    private final AtomicBoolean submissionClaimed = new AtomicBoolean(false);
    private long attemptSessionId;
    private String currentSubmissionToken;
    private long startedAtMillis;
    private boolean attemptTimerEnabled = true;
    private QuizTimer timer;
    private JDialog activeConfirmDialog;

    // ---- Header & Timer UI ----
    private final JLabel quizTitleLabel = new JLabel("No quiz loaded");
    private final JLabel quizMetaLabel = new JLabel(" ");
    private final JLabel headerProgressLabel = new JLabel("Question 0 of 0");
    private final JProgressBar attemptProgressBar = new JProgressBar(0, 1);

    private Color timerPillBg = UIUtil.WARNING_LIGHT;
    private Color timerPillBorder = UIUtil.WARNING;
    private final JPanel timerBadge = new JPanel(new BorderLayout(0, 1)) {
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            RoundRectangle2D.Float pill = new RoundRectangle2D.Float(1, 1, getWidth() - 2f, getHeight() - 2f, 14, 14);
            g2.setColor(timerPillBg);
            g2.fill(pill);
            g2.setColor(timerPillBorder);
            g2.draw(pill);
            g2.dispose();
            super.paintComponent(g);
        }
    };
    private final JLabel timerCaptionLabel = new JLabel("TIME REMAINING", SwingConstants.CENTER);
    private final JLabel timerLabel = new JLabel("00:00", SwingConstants.CENTER);

    // ---- Question Card & Navigator Sidebar ----
    private final JPanel questionContent = new JPanel(new BorderLayout());
    private final JPanel palettePanel = new JPanel();
    private final JLabel paletteSummaryLabel = new JLabel("0 of 0 answered");
    private final List<UIUtil.QuestionNavTile> paletteTiles = new ArrayList<>();

    // ---- Navigation & Submission Controls ----
    private final JButton prevButton = UIUtil.compactSecondaryButton("Previous");
    private final JButton clearButton = UIUtil.compactSecondaryButton("Clear");
    private final JButton nextButton = UIUtil.compactPrimaryButton("Next");
    private final JButton submitButton = UIUtil.withIcon(
            UIUtil.successButton("Submit Quiz"), UIUtil.IconType.CHECK, 15, Color.WHITE);
    private final JLabel footerStatusLabel = new JLabel("0 answered");

    private JPanel optionsPanel;
    private ButtonGroup currentOptionGroup = new ButtonGroup();

    /** Creates a timer listener bound to a specific attempt session so stale callbacks are ignored. */
    private QuizTimer.QuizTimerListener createTimerListener(long sessionId) {
        return new QuizTimer.QuizTimerListener() {
            @Override
            public void onTick(int secondsRemaining) {
                SwingUtilities.invokeLater(() -> {
                    if (sessionId != attemptSessionId || !attemptActive) {
                        return;
                    }
                    timerLabel.setText(QuizTimer.format(secondsRemaining));
                    applyTimerVisualState(secondsRemaining);
                });
            }

            @Override
            public void onTimeExpired() {
                SwingUtilities.invokeLater(() -> {
                    if (sessionId != attemptSessionId || !attemptActive || submissionClaimed.get()) {
                        return;
                    }
                    timerLabel.setText("00:00");
                    timerCaptionLabel.setText("TIME EXPIRED");
                    applyTimerVisualState(0);
                    disposeActiveConfirmDialog();
                    submitQuiz(true);
                });
            }
        };
    }

    public QuizAttemptPanel(ParticipantDashboard dashboard, Participant participant) {
        this(dashboard, participant, new ResultService());
    }

    public QuizAttemptPanel(ParticipantDashboard dashboard, Participant participant, ResultService resultService) {
        this.dashboard = dashboard;
        this.participant = participant;
        this.resultService = resultService != null ? resultService : new ResultService();
        setLayout(new BorderLayout(0, UIUtil.SPACE_MD));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        add(buildHeader(), BorderLayout.NORTH);
        add(buildSplitWorkspace(), BorderLayout.CENTER);

        prevButton.addActionListener(e -> navigate(-1));
        nextButton.addActionListener(e -> navigate(1));
        clearButton.addActionListener(e -> clearCurrentSelection());
        submitButton.addActionListener(e -> submitQuiz(false));
    }

    private JPanel buildHeader() {
        UIUtil.RoundedCardPanel header = new UIUtil.RoundedCardPanel(new BorderLayout(UIUtil.SPACE_LG, 0));
        header.setAccent(UIUtil.PRIMARY, UIUtil.AccentPosition.LEFT);
        header.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        JPanel left = new JPanel(new GridBagLayout());
        left.setOpaque(false);
        GridBagConstraints lc = new GridBagConstraints();
        lc.gridx = 0;
        lc.weightx = 1.0;
        lc.fill = GridBagConstraints.HORIZONTAL;
        lc.anchor = GridBagConstraints.WEST;

        quizTitleLabel.setFont(UIUtil.subTitleFont());
        quizTitleLabel.setForeground(UIUtil.TEXT);
        quizTitleLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));

        headerProgressLabel.setFont(UIUtil.smallBoldFont());
        headerProgressLabel.setForeground(UIUtil.ACCENT);

        quizMetaLabel.setFont(UIUtil.smallFont());
        quizMetaLabel.setForeground(UIUtil.TEXT_SECONDARY);
        quizMetaLabel.setMinimumSize(new Dimension(0, 16));

        attemptProgressBar.setPreferredSize(new Dimension(120, 6));
        attemptProgressBar.setForeground(UIUtil.ACCENT);
        attemptProgressBar.setBackground(UIUtil.BORDER);
        attemptProgressBar.setBorderPainted(false);

        lc.gridy = 0;
        lc.insets = new Insets(0, 0, 2, 0);
        left.add(quizTitleLabel, lc);

        lc.gridy = 1;
        lc.insets = new Insets(0, 0, 8, 0);
        JPanel metaRow = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_MD, 0));
        metaRow.setOpaque(false);
        metaRow.add(headerProgressLabel);
        metaRow.add(quizMetaLabel);
        left.add(metaRow, lc);

        lc.gridy = 2;
        lc.insets = new Insets(0, 0, 0, 0);
        left.add(attemptProgressBar, lc);

        header.add(left, BorderLayout.CENTER);

        // High-contrast Pill Timer anchored EAST
        timerCaptionLabel.setFont(UIUtil.kickerFont());
        timerCaptionLabel.setForeground(UIUtil.WARNING_TEXT);

        timerLabel.setFont(UIUtil.monoBoldFont());
        timerLabel.setForeground(UIUtil.WARNING_TEXT);
        timerLabel.setIcon(UIUtil.vectorIcon(UIUtil.IconType.TIMER, 18, UIUtil.WARNING_HOVER));
        timerLabel.setIconTextGap(8);

        timerBadge.setOpaque(false);
        timerBadge.setPreferredSize(new Dimension(168, 56));
        timerBadge.setMinimumSize(new Dimension(168, 56));
        timerBadge.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
        timerBadge.add(timerCaptionLabel, BorderLayout.NORTH);
        timerBadge.add(timerLabel, BorderLayout.CENTER);
        header.add(timerBadge, BorderLayout.EAST);

        return header;
    }

    private void applyTimerVisualState(int secondsRemaining) {
        if (secondsRemaining <= 60) {
            timerPillBg = UIUtil.DANGER_LIGHT;
            timerPillBorder = UIUtil.DANGER;
            timerCaptionLabel.setText(secondsRemaining <= 0 ? "TIME EXPIRED" : "FINAL MINUTE");
            timerCaptionLabel.setForeground(UIUtil.DANGER_TEXT);
            timerLabel.setForeground(UIUtil.DANGER);
            timerLabel.setIcon(UIUtil.vectorIcon(UIUtil.IconType.TIMER, 18, UIUtil.DANGER));
        } else {
            timerPillBg = UIUtil.WARNING_LIGHT;
            timerPillBorder = UIUtil.WARNING;
            timerCaptionLabel.setText("TIME REMAINING");
            timerCaptionLabel.setForeground(UIUtil.WARNING_TEXT);
            timerLabel.setForeground(UIUtil.WARNING_TEXT);
            timerLabel.setIcon(UIUtil.vectorIcon(UIUtil.IconType.TIMER, 18, UIUtil.WARNING_HOVER));
        }
        timerBadge.repaint();
    }

    private void applyDisabledTimerVisualState() {
        timerPillBg = UIUtil.SURFACE_ELEVATED;
        timerPillBorder = UIUtil.BORDER_STRONG;
        timerCaptionLabel.setText("UNTIMED MODE");
        timerCaptionLabel.setForeground(UIUtil.TEXT_SECONDARY);
        timerLabel.setText("Untimed");
        timerLabel.setForeground(UIUtil.TEXT_SECONDARY);
        timerLabel.setIcon(UIUtil.vectorIcon(UIUtil.IconType.TIMER, 18, UIUtil.TEXT_SECONDARY));
        timerBadge.repaint();
    }

    private JPanel buildSplitWorkspace() {
        JPanel split = new JPanel(new GridBagLayout());
        split.setBackground(UIUtil.BACKGROUND);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1.0;

        // Left/Center (70%): Question Card + Navigation Action Bar
        JPanel leftColumn = new JPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        leftColumn.setOpaque(false);
        leftColumn.setMinimumSize(new Dimension(0, 0));

        questionContent.setOpaque(false);
        questionContent.setMinimumSize(new Dimension(0, 0));
        leftColumn.add(questionContent, BorderLayout.CENTER);
        leftColumn.add(buildQuestionActionBar(), BorderLayout.SOUTH);

        gc.gridx = 0;
        gc.weightx = 0.70;
        gc.insets = new Insets(0, 0, 0, UIUtil.SPACE_MD);
        split.add(leftColumn, gc);

        // Right Sidebar (30%): Question Navigator + Legend + Submit Quiz CTA
        gc.gridx = 1;
        gc.weightx = 0.30;
        gc.insets = new Insets(0, 0, 0, 0);
        split.add(buildNavigatorSidebar(), gc);

        return split;
    }

    private JPanel buildQuestionActionBar() {
        UIUtil.RoundedCardPanel bar = new UIUtil.RoundedCardPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        bar.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_SM, UIUtil.SPACE_MD, UIUtil.SPACE_SM, UIUtil.SPACE_MD));

        JPanel leftBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        leftBtns.setOpaque(false);
        leftBtns.add(prevButton);
        leftBtns.add(clearButton);

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        rightBtns.setOpaque(false);
        nextButton.setIcon(UIUtil.vectorIcon(UIUtil.IconType.ARROW_RIGHT, 14, Color.WHITE));
        nextButton.setDisabledIcon(UIUtil.vectorIcon(UIUtil.IconType.ARROW_RIGHT, 14, UIUtil.TEXT_SUBTLE));
        nextButton.setHorizontalTextPosition(SwingConstants.LEFT);
        nextButton.setIconTextGap(6);
        rightBtns.add(nextButton);

        bar.add(leftBtns, BorderLayout.WEST);
        bar.add(rightBtns, BorderLayout.EAST);
        return bar;
    }

    private JPanel buildNavigatorSidebar() {
        UIUtil.RoundedCardPanel sidebar = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        sidebar.setMinimumSize(new Dimension(205, 200));
        sidebar.setPreferredSize(new Dimension(245, 400));
        sidebar.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_MD, UIUtil.SPACE_MD, UIUtil.SPACE_MD));

        JPanel palHeader = new JPanel(new BorderLayout(0, 2));
        palHeader.setOpaque(false);
        palHeader.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UIUtil.BORDER),
                BorderFactory.createEmptyBorder(0, 0, UIUtil.SPACE_SM, 0)));

        JLabel palTitle = new JLabel("Question Navigator");
        palTitle.setFont(UIUtil.headingFont());
        palTitle.setForeground(UIUtil.TEXT);

        paletteSummaryLabel.setFont(UIUtil.smallFont());
        paletteSummaryLabel.setForeground(UIUtil.TEXT_SECONDARY);

        palHeader.add(palTitle, BorderLayout.NORTH);
        palHeader.add(paletteSummaryLabel, BorderLayout.SOUTH);
        sidebar.add(palHeader, BorderLayout.NORTH);

        palettePanel.setOpaque(false);
        JPanel palNorthWrap = new JPanel(new BorderLayout());
        palNorthWrap.setOpaque(false);
        palNorthWrap.add(palettePanel, BorderLayout.NORTH);

        JScrollPane palScroll = new JScrollPane(
                palNorthWrap,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        palScroll.setBorder(null);
        palScroll.getViewport().setBackground(UIUtil.SURFACE);
        sidebar.add(palScroll, BorderLayout.CENTER);

        // Bottom: Swatch Legend + Prominent Submit Quiz Button
        JPanel bottom = new JPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        bottom.setOpaque(false);

        JPanel legend = new JPanel(new GridLayout(3, 1, 0, 6));
        legend.setOpaque(false);
        legend.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIUtil.BORDER),
                BorderFactory.createEmptyBorder(UIUtil.SPACE_SM, 0, 0, 0)));
        legend.add(createLegendItem("Current Question", UIUtil.PRIMARY, UIUtil.ACCENT));
        legend.add(createLegendItem("Answered", UIUtil.ACCENT, UIUtil.ACCENT_HOVER));
        legend.add(createLegendItem("Unanswered", UIUtil.SURFACE, UIUtil.BORDER_STRONG));

        JPanel submitWrap = new JPanel(new BorderLayout());
        submitWrap.setOpaque(false);
        submitButton.setPreferredSize(new Dimension(200, 42));
        submitWrap.add(submitButton, BorderLayout.CENTER);

        bottom.add(legend, BorderLayout.NORTH);
        bottom.add(submitWrap, BorderLayout.SOUTH);
        sidebar.add(bottom, BorderLayout.SOUTH);

        return sidebar;
    }

    private JLabel createLegendItem(String text, Color fill, Color stroke) {
        JLabel label = new JLabel(text, new SwatchIcon(11, fill, stroke), SwingConstants.LEFT);
        label.setIconTextGap(8);
        label.setFont(UIUtil.smallFont());
        label.setForeground(UIUtil.TEXT_SECONDARY);
        return label;
    }

    /** Returns whether a countdown timer thread is active for the current attempt. */
    public boolean isTimerActiveForCurrentAttempt() {
        return attemptActive && attemptTimerEnabled && timer != null;
    }

    /** Returns true when a quiz attempt is currently active and not yet submitted. */
    public boolean isAttemptInProgress() {
        return attemptActive && !submissionClaimed.get() && currentQuiz != null;
    }

    /**
     * Stops any running timer thread and marks the active attempt as abandoned.
     * Safe to call repeatedly from navigation guards, window close, or logout.
     */
    public void cancelActiveAttempt() {
        attemptActive = false;
        attemptSessionId++;
        disposeActiveConfirmDialog();
        if (timer != null) {
            timer.stop();
            timer = null;
        }
    }

    public boolean prepareQuiz(Quiz quiz) {
        return prepareQuiz(quiz, true);
    }

    /**
     * Loads a quiz, builds the question palette, and starts the countdown thread.
     */
    public boolean prepareQuiz(Quiz quiz, boolean showErrorDialog) {
        try {
            cancelActiveAttempt();
            if (quiz == null) {
                currentQuiz = null;
                if (showErrorDialog) {
                    UIUtil.error(this, "Selected quiz could not be loaded.");
                }
                return false;
            }
            if (dashboard != null) {
                Quiz latestQuiz = quizService.getQuizById(quiz.getId());
                if (latestQuiz == null || !latestQuiz.isApproved()) {
                    currentQuiz = null;
                    if (showErrorDialog) {
                        UIUtil.error(this, "This quiz is not currently approved for participant attempts.");
                    }
                    return false;
                }
                quiz = latestQuiz;
            }
            currentQuiz = quiz;
            questions = quizService.getQuestionsForQuiz(quiz.getId());
            if (questions.isEmpty()) {
                currentQuiz = null;
                if (showErrorDialog) {
                    UIUtil.error(this, "This quiz currently has no questions and cannot be started.");
                }
                return false;
            }
            selectedAnswers.clear();
            currentIndex = 0;
            submissionClaimed.set(false);
            attemptActive = true;
            long sessionId = ++attemptSessionId;
            currentSubmissionToken = UUID.randomUUID().toString();
            startedAtMillis = System.currentTimeMillis();
            attemptTimerEnabled = resultService.isTimerEnabled();

            quizTitleLabel.setText(quiz.getTitle());
            String participantName = (participant != null && participant.getName() != null)
                    ? participant.getName() : "Participant";
            quizMetaLabel.setText(participantName
                    + "  •  " + quiz.getTotalMarks() + " Marks  •  "
                    + (attemptTimerEnabled ? (quiz.getDurationMinutes() + " min limit") : "Untimed"));

            attemptProgressBar.setMaximum(questions.size());
            attemptProgressBar.setValue(0);

            submitButton.setEnabled(true);
            clearButton.setEnabled(true);

            buildPaletteButtons();
            renderQuestion();

            if (attemptTimerEnabled) {
                int initialSeconds = quiz.getDurationMinutes() * 60;
                timerLabel.setText(QuizTimer.format(initialSeconds));
                applyTimerVisualState(initialSeconds);
                timer = new QuizTimer(initialSeconds, createTimerListener(sessionId));
                timer.start();
            } else {
                timer = null;
                applyDisabledTimerVisualState();
            }
            return true;

        } catch (DatabaseException e) {
            cancelActiveAttempt();
            currentQuiz = null;
            if (showErrorDialog) {
                UIUtil.error(this, "Could not load quiz questions:\n" + e.getMessage());
            }
            return false;
        }
    }

    /** Builds the interactive QuestionNavTile grid inside Question Navigator. */
    private void buildPaletteButtons() {
        palettePanel.removeAll();
        paletteTiles.clear();

        int cols = 4;
        int rows = (int) Math.ceil((double) questions.size() / cols);
        palettePanel.setLayout(new GridLayout(Math.max(rows, 1), cols, 8, 8));

        for (int i = 0; i < questions.size(); i++) {
            final int index = i;
            UIUtil.QuestionNavTile tile = new UIUtil.QuestionNavTile(i + 1);
            tile.addActionListener(e -> jumpToQuestion(index));
            paletteTiles.add(tile);
            palettePanel.add(tile);
        }
        palettePanel.revalidate();
        palettePanel.repaint();
    }

    /** Updates QuestionNavTile states and progress indicators based on current & answered states. */
    private void refreshPaletteState() {
        for (int i = 0; i < questions.size(); i++) {
            UIUtil.QuestionNavTile tile = paletteTiles.get(i);
            Question q = questions.get(i);
            boolean isAnswered = selectedAnswers.containsKey(q.getId());
            boolean isCurrent = (i == currentIndex);

            if (isCurrent) {
                tile.setTileState(UIUtil.QuestionNavTile.TileState.CURRENT);
            } else if (isAnswered) {
                tile.setTileState(UIUtil.QuestionNavTile.TileState.ANSWERED);
            } else {
                tile.setTileState(UIUtil.QuestionNavTile.TileState.UNANSWERED);
            }
        }

        int total = questions.size();
        int answeredCount = selectedAnswers.size();
        headerProgressLabel.setText("Question " + (currentIndex + 1) + " of " + total);
        paletteSummaryLabel.setText(answeredCount + " of " + total + " answered");
        footerStatusLabel.setText(answeredCount + " / " + total + " answered");
        attemptProgressBar.setMaximum(Math.max(total, 1));
        attemptProgressBar.setValue(answeredCount);

        if (currentIndex < questions.size()) {
            clearButton.setEnabled(attemptActive && !submissionClaimed.get()
                    && selectedAnswers.containsKey(questions.get(currentIndex).getId()));
        }
    }

    private void jumpToQuestion(int target) {
        if (!attemptActive || submissionClaimed.get() || target < 0 || target >= questions.size()) {
            return;
        }
        rememberSelection();
        currentIndex = target;
        renderQuestion();
    }

    /** Rebuilds the elevated Question Card and A/B/C/D OptionCardButtons. */
    private void renderQuestion() {
        Question question = questions.get(currentIndex);

        UIUtil.RoundedCardPanel outerCard = new UIUtil.RoundedCardPanel(new BorderLayout());
        outerCard.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_LG, UIUtil.SPACE_XL, UIUtil.SPACE_LG, UIUtil.SPACE_XL));

        JPanel cardInner = new ViewportWidthPanel();
        cardInner.setLayout(new GridBagLayout());
        cardInner.setOpaque(false);

        GridBagConstraints cc = new GridBagConstraints();
        cc.gridx = 0;
        cc.weightx = 1.0;
        cc.fill = GridBagConstraints.HORIZONTAL;
        cc.anchor = GridBagConstraints.NORTHWEST;

        // Top Question Header: Q1 Marigold pill + Marks pill
        JPanel qTop = new JPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        qTop.setOpaque(false);
        qTop.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UIUtil.BORDER),
                BorderFactory.createEmptyBorder(0, 0, UIUtil.SPACE_MD, 0)));

        JPanel titleLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        titleLeft.setOpaque(false);
        titleLeft.add(UIUtil.badge("Q" + (currentIndex + 1), UIUtil.WARNING_LIGHT, UIUtil.WARNING_TEXT));

        JLabel qNumberLabel = new JLabel("Question " + (currentIndex + 1) + " of " + questions.size());
        qNumberLabel.setFont(UIUtil.subTitleFont());
        qNumberLabel.setForeground(UIUtil.TEXT);
        qNumberLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));
        titleLeft.add(qNumberLabel);
        qTop.add(titleLeft, BorderLayout.WEST);

        JLabel marksBadge = UIUtil.badge(
                question.getMarks() + " Mark" + (question.getMarks() > 1 ? "s" : ""),
                UIUtil.ACCENT_SOFT, UIUtil.ACCENT_HOVER);
        qTop.add(marksBadge, BorderLayout.EAST);

        cc.gridy = 0;
        cc.insets = new Insets(0, 0, UIUtil.SPACE_LG, 0);
        cardInner.add(qTop, cc);

        // Prompt
        JTextArea qText = createWrappingTextArea(question.getText(), 76);
        qText.setFont(UIUtil.normalFont().deriveFont(15.5f));
        qText.setForeground(UIUtil.TEXT);
        qText.setOpaque(false);
        qText.setBorder(null);

        cc.gridy = 1;
        cc.insets = new Insets(0, 0, UIUtil.SPACE_LG, 0);
        cardInner.add(qText, cc);

        // Interactive OptionCardButtons
        optionsPanel = new JPanel(new GridBagLayout());
        optionsPanel.setOpaque(false);
        currentOptionGroup = new ButtonGroup();

        GridBagConstraints oc = new GridBagConstraints();
        oc.gridx = 0;
        oc.weightx = 1.0;
        oc.fill = GridBagConstraints.HORIZONTAL;
        oc.anchor = GridBagConstraints.NORTHWEST;

        long selected = selectedAnswers.getOrDefault(question.getId(), -1L);
        List<Option> opts = question.getOptions();
        for (int i = 0; i < opts.size(); i++) {
            Option option = opts.get(i);
            UIUtil.OptionCardButton optionCard = createOptionCard(option, option.getId() == selected);
            oc.gridy = i;
            oc.insets = new Insets(0, 0, i < opts.size() - 1 ? 10 : 0, 0);
            optionsPanel.add(optionCard, oc);
        }

        cc.gridy = 2;
        cc.insets = new Insets(0, 0, 0, 0);
        cardInner.add(optionsPanel, cc);

        cc.gridy = 3;
        cc.weighty = 1.0;
        cc.fill = GridBagConstraints.BOTH;
        JPanel spacer = new JPanel();
        spacer.setOpaque(false);
        cardInner.add(spacer, cc);

        JScrollPane cardScroll = new JScrollPane(
                cardInner,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        cardScroll.setBorder(null);
        cardScroll.getViewport().setBackground(UIUtil.SURFACE);
        outerCard.add(cardScroll, BorderLayout.CENTER);

        questionContent.removeAll();
        questionContent.add(outerCard, BorderLayout.CENTER);
        questionContent.revalidate();
        questionContent.repaint();

        prevButton.setEnabled(currentIndex > 0);
        nextButton.setEnabled(currentIndex < questions.size() - 1);
        refreshPaletteState();
    }

    /** Creates an OptionCardButton while preserving ButtonGroup & clientProperty("optionId"). */
    private UIUtil.OptionCardButton createOptionCard(Option option, boolean isSelected) {
        UIUtil.OptionCardButton card = new UIUtil.OptionCardButton(
                option.getLetter(), option.getOptionText(), option.getId(), isSelected);
        JRadioButton radio = card.getRadioButton();
        currentOptionGroup.add(radio);

        MouseAdapter clickHandler = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (attemptActive && !submissionClaimed.get()) {
                    radio.setSelected(true);
                    updateAllOptionStyles();
                    rememberSelection();
                    refreshPaletteState();
                }
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                if (attemptActive && !submissionClaimed.get()) {
                    card.setHovered(true);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (card.getMousePosition(true) == null) {
                    card.setHovered(false);
                }
            }
        };

        card.addMouseListener(clickHandler);
        card.getTextArea().addMouseListener(clickHandler);
        for (Component sub : card.getComponents()) {
            sub.addMouseListener(clickHandler);
        }
        radio.addActionListener(e -> {
            updateAllOptionStyles();
            rememberSelection();
            refreshPaletteState();
        });

        return card;
    }

    private void clearCurrentSelection() {
        if (!attemptActive || submissionClaimed.get() || currentQuiz == null || currentIndex >= questions.size()) {
            return;
        }
        currentOptionGroup.clearSelection();
        selectedAnswers.remove(questions.get(currentIndex).getId());
        updateAllOptionStyles();
        refreshPaletteState();
    }

    /** Creates a JTextArea whose preferred height tracks viewport width cleanly. */
    private JTextArea createWrappingTextArea(String text, int horizontalOverheadPx) {
        JTextArea area = new JTextArea(text) {
            @Override
            public Dimension getPreferredSize() {
                int containerWidth = getParent() != null && getParent().getWidth() > 100
                        ? getParent().getWidth() - 18
                        : Math.max(questionContent.getWidth() - horizontalOverheadPx, 200);
                if (getSize().width != containerWidth) {
                    setSize(new Dimension(containerWidth, Short.MAX_VALUE));
                }
                Dimension pref = super.getPreferredSize();
                return new Dimension(Math.min(pref.width, 180), pref.height);
            }
        };
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setFocusable(false);
        return area;
    }

    private void updateAllOptionStyles() {
        if (optionsPanel == null) {
            return;
        }
        for (Component c : optionsPanel.getComponents()) {
            if (c instanceof UIUtil.OptionCardButton card) {
                card.refreshVisualState();
            }
        }
    }

    private void navigate(int direction) {
        if (!attemptActive || submissionClaimed.get()) {
            return;
        }
        rememberSelection();
        int target = currentIndex + direction;
        if (target >= 0 && target < questions.size()) {
            currentIndex = target;
            renderQuestion();
        }
    }

    private void rememberSelection() {
        if (optionsPanel == null || currentQuiz == null || currentIndex >= questions.size()) {
            return;
        }
        Question question = questions.get(currentIndex);
        long chosen = -1L;

        for (Component c : optionsPanel.getComponents()) {
            if (c instanceof UIUtil.OptionCardButton card) {
                JRadioButton radio = card.getRadioButton();
                if (radio.isSelected()) {
                    Object rawOptionId = radio.getClientProperty("optionId");
                    if (rawOptionId instanceof Number num) {
                        chosen = num.longValue();
                    }
                }
            }
        }

        if (chosen > 0) {
            selectedAnswers.put(question.getId(), chosen);
        } else {
            selectedAnswers.remove(question.getId());
        }
    }

    /**
     * Submits the quiz attempt transactionally.
     * Prevents duplicate submissions and asks confirmation before manual submission.
     */
    private void submitQuiz(boolean timedOut) {
        if (!attemptActive || submissionClaimed.get() || currentQuiz == null) {
            return;
        }

        rememberSelection();

        if (!timedOut) {
            int total = questions.size();
            int answered = selectedAnswers.size();
            int unanswered = total - answered;

            String confirmMsg = "Quiz Submission Summary:\n"
                    + "• Total Questions: " + total + "\n"
                    + "• Answered: " + answered + "\n"
                    + "• Unanswered: " + unanswered + "\n\n"
                    + (unanswered > 0 ? "You have " + unanswered + " unanswered question(s).\n" : "")
                    + "Are you sure you want to finish and submit?";

            if (!confirmManualSubmission(confirmMsg)) {
                return;
            }
            if (!attemptActive || submissionClaimed.get()) {
                return;
            }
        }

        if (!submissionClaimed.compareAndSet(false, true)) {
            return;
        }

        attemptActive = false;
        attemptSessionId++;
        submitButton.setEnabled(false);
        prevButton.setEnabled(false);
        nextButton.setEnabled(false);
        clearButton.setEnabled(false);

        if (timer != null) {
            timer.stop();
            timer = null;
        }

        List<Answer> answers = new ArrayList<>();
        for (Question question : questions) {
            answers.add(new Answer(question.getId(), selectedAnswers.getOrDefault(question.getId(), -1L)));
        }

        long allowedSeconds = currentQuiz.getDurationMinutes() * 60L;
        long timeTaken = Math.max(0L, (System.currentTimeMillis() - startedAtMillis) / 1000);
        boolean effectiveTimedOut = attemptTimerEnabled && timedOut;
        if (effectiveTimedOut) {
            timeTaken = allowedSeconds;
        }

        Result persistedResult = null;
        boolean submittedAsTimedOut = effectiveTimedOut;

        try {
            try {
                persistedResult = resultService.submitTokenizedAttempt(currentQuiz, questions,
                        participant.getId(), participant.getName(), answers,
                        timeTaken, effectiveTimedOut, currentSubmissionToken);
            } catch (TimeExpiredException e) {
                submittedAsTimedOut = true;
                persistedResult = resultService.submitTokenizedAttempt(currentQuiz, questions,
                        participant.getId(), participant.getName(), answers,
                        allowedSeconds, true, currentSubmissionToken);
            }
            if (persistedResult == null) {
                throw new IllegalStateException("Submission completed without a Result object.");
            }
        } catch (TimeExpiredException | InvalidQuizException | DatabaseException e) {
            restoreAttemptAfterPreCommitFailure("Submission failed:\n" + e.getMessage());
            return;
        } catch (RuntimeException ex) {
            System.err.println("[QuizAttemptPanel] Unexpected error during submission: " + ex.getMessage());
            ex.printStackTrace(System.err);
            boolean committed = resultService.isSubmissionCompleted(
                    participant.getId(), currentQuiz.getId(), currentSubmissionToken);
            if (!committed) {
                restoreAttemptAfterPreCommitFailure("Unexpected submission error:\n" + ex.getMessage());
                return;
            }
            recoverToAttemptsAfterPostCommitError();
            return;
        }

        if (dashboard == null) {
            return;
        }

        boolean resultDisplayed = false;
        Map<Integer, Long> answersSnapshot = new HashMap<>(selectedAnswers);
        try {
            dashboard.showResult(persistedResult, currentQuiz, questions, answersSnapshot);
            resultDisplayed = true;
        } catch (RuntimeException ex) {
            System.err.println("[QuizAttemptPanel] Failed to render ResultPanel after DB commit: " + ex.getMessage());
            ex.printStackTrace(System.err);
        }

        try {
            dashboard.refreshStatistics();
        } catch (RuntimeException ex) {
            System.err.println("[QuizAttemptPanel] Failed to refresh dashboard statistics after submission: " + ex.getMessage());
            ex.printStackTrace(System.err);
        }

        if (!resultDisplayed) {
            recoverToAttemptsAfterPostCommitError();
            return;
        }

        if (submittedAsTimedOut) {
            dashboard.setStatus("Time limit reached — quiz was automatically submitted.");
            showNonBlockingNotice("Time Expired",
                    "Time limit reached! Your quiz has been automatically submitted.");
        }
    }

    private void restoreAttemptAfterPreCommitFailure(String message) {
        UIUtil.error(this, message);
        submissionClaimed.set(false);
        attemptActive = true;
        submitButton.setEnabled(true);
        prevButton.setEnabled(currentIndex > 0);
        nextButton.setEnabled(currentIndex < questions.size() - 1);
        clearButton.setEnabled(selectedAnswers.containsKey(questions.get(currentIndex).getId()));
    }

    private void recoverToAttemptsAfterPostCommitError() {
        try {
            dashboard.showCard("attempts");
        } catch (RuntimeException navEx) {
            System.err.println("[QuizAttemptPanel] Failed fallback navigation to My Attempts: " + navEx.getMessage());
            navEx.printStackTrace(System.err);
        }
        UIUtil.error(dashboard,
                "Your quiz submission was saved to your account, but the result summary screen could not be displayed.\n"
                        + "You can open your saved result from My Attempts.");
    }

    private boolean confirmManualSubmission(String message) {
        JOptionPane pane = new JOptionPane(
                message, JOptionPane.QUESTION_MESSAGE, JOptionPane.YES_NO_OPTION);
        JDialog dialog = pane.createDialog(this, "Confirm Action");
        activeConfirmDialog = dialog;
        try {
            dialog.setVisible(true);
        } finally {
            if (activeConfirmDialog == dialog) {
                activeConfirmDialog = null;
            }
            dialog.dispose();
        }
        Object value = pane.getValue();
        return value instanceof Integer choice && choice == JOptionPane.YES_OPTION;
    }

    private void disposeActiveConfirmDialog() {
        JDialog dialog = activeConfirmDialog;
        if (dialog != null) {
            activeConfirmDialog = null;
            dialog.dispose();
        }
    }

    private void showNonBlockingNotice(String title, String message) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JOptionPane pane = new JOptionPane(message, JOptionPane.INFORMATION_MESSAGE);
        JDialog notice = pane.createDialog(owner, title);
        notice.setModal(false);
        notice.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        Timer autoClose = new Timer(5000, e -> notice.dispose());
        autoClose.setRepeats(false);
        notice.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent e) {
                autoClose.stop();
            }
        });
        autoClose.start();
        notice.setVisible(true);
    }

    /** Crisp geometric swatch icon for the navigator legend. */
    private static final class SwatchIcon implements Icon {
        private final int size;
        private final Color fill;
        private final Color stroke;

        private SwatchIcon(int size, Color fill, Color stroke) {
            this.size = size;
            this.fill = fill;
            this.stroke = stroke;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fill);
            g2.fillRoundRect(x, y, size, size, 4, 4);
            g2.setColor(stroke);
            g2.drawRoundRect(x, y, size - 1, size - 1, 4, 4);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }

    /** Tracks JScrollPane viewport width so long questions and options wrap cleanly. */
    private static final class ViewportWidthPanel extends JPanel implements Scrollable {
        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
            return 48;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
