package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.model.Feedback;
import com.quizplatform.model.Option;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.Result;
import com.quizplatform.service.ResultService;
import com.quizplatform.service.SystemSettingsService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Scholar Studio 2.0 assessment results & scrollable question-by-question review screen.
 * Preserves showResult(Result, Quiz, List<Question>, Map<Integer, Long>) and all feedback loading.
 */
public class ResultPanel extends JPanel {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final ParticipantDashboard dashboard;
    private final ResultService resultService = new ResultService();

    // ---- Hero Banner ----
    private final UIUtil.RoundedCardPanel heroSurface = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
    private final JLabel quizTitleHeaderLabel = new JLabel("Assessment Summary");
    private final JLabel completionMetaLabel = new JLabel(" ");
    private final JLabel percentageLabel = new JLabel("0.0%", SwingConstants.LEFT);
    private final JLabel scoreHeroLabel = new JLabel("Marks: 0 / 0", SwingConstants.LEFT);
    private final JLabel thresholdNoteLabel = new JLabel("Pass mark: 60%");
    private final JPanel passFailBadgeSlot = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    private final JProgressBar percentageBar = new JProgressBar(0, 100);

    // ---- Breakdown Metrics ----
    private final JLabel statQuestions = new JLabel("-", SwingConstants.LEFT);
    private final JLabel statAttemptedSub = new JLabel(" ", SwingConstants.LEFT);
    private final JLabel statCorrect = new JLabel("-", SwingConstants.LEFT);
    private final JLabel statIncorrect = new JLabel("-", SwingConstants.LEFT);
    private final JLabel statUnanswered = new JLabel("-", SwingConstants.LEFT);
    private final JLabel statTimeTaken = new JLabel("-", SwingConstants.LEFT);

    // ---- Scrollable Review Cards + Feedback ----
    private final JPanel reviewCardsStack = new JPanel();
    private JScrollPane reviewScrollPane;
    private final JTextArea feedbackArea = new JTextArea();

    public ResultPanel(ParticipantDashboard dashboard) {
        this.dashboard = dashboard;
        setLayout(new BorderLayout(0, UIUtil.SPACE_MD));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        add(buildHeroCard(), BorderLayout.NORTH);
        add(buildBodyArea(), BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
    }

    private JPanel buildHeroCard() {
        heroSurface.setAccent(UIUtil.ACCENT, UIUtil.AccentPosition.LEFT);
        heroSurface.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        JPanel topArea = new JPanel(new BorderLayout(UIUtil.SPACE_LG, 4));
        topArea.setOpaque(false);

        JPanel titleRow = new JPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        titleRow.setOpaque(false);
        quizTitleHeaderLabel.setFont(UIUtil.subTitleFont());
        quizTitleHeaderLabel.setForeground(UIUtil.TEXT);
        quizTitleHeaderLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));

        completionMetaLabel.setFont(UIUtil.smallFont());
        completionMetaLabel.setForeground(UIUtil.TEXT_SECONDARY);
        completionMetaLabel.setHorizontalAlignment(SwingConstants.RIGHT);

        titleRow.add(quizTitleHeaderLabel, BorderLayout.WEST);
        titleRow.add(completionMetaLabel, BorderLayout.EAST);

        JPanel scoreStrip = new JPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        scoreStrip.setOpaque(false);

        JPanel scoreLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_MD, 0));
        scoreLeft.setOpaque(false);

        percentageLabel.setFont(UIUtil.kpiFont());
        percentageLabel.setForeground(UIUtil.ACCENT);
        percentageLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));

        scoreHeroLabel.setFont(UIUtil.subTitleFont());
        scoreHeroLabel.setForeground(UIUtil.TEXT);
        scoreHeroLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));

        passFailBadgeSlot.setOpaque(false);

        scoreLeft.add(percentageLabel);
        scoreLeft.add(scoreHeroLabel);
        scoreLeft.add(passFailBadgeSlot);

        thresholdNoteLabel.setFont(UIUtil.smallFont());
        thresholdNoteLabel.setForeground(UIUtil.TEXT_SECONDARY);
        thresholdNoteLabel.setVerticalAlignment(SwingConstants.CENTER);

        scoreStrip.add(scoreLeft, BorderLayout.CENTER);
        scoreStrip.add(thresholdNoteLabel, BorderLayout.EAST);

        percentageBar.setStringPainted(false);
        percentageBar.setPreferredSize(new Dimension(100, 6));
        percentageBar.setBackground(UIUtil.BORDER);
        percentageBar.setForeground(UIUtil.SUCCESS);
        percentageBar.setBorderPainted(false);

        topArea.add(titleRow, BorderLayout.NORTH);
        topArea.add(scoreStrip, BorderLayout.CENTER);
        topArea.add(percentageBar, BorderLayout.SOUTH);

        heroSurface.add(topArea, BorderLayout.NORTH);

        JPanel metricsGrid = new JPanel(new GridLayout(1, 5, UIUtil.SPACE_SM, 0));
        metricsGrid.setOpaque(false);
        metricsGrid.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, UIUtil.BORDER),
                BorderFactory.createEmptyBorder(UIUtil.SPACE_SM, 0, 0, 0)));

        statQuestions.setForeground(UIUtil.TEXT);
        statAttemptedSub.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        statAttemptedSub.setForeground(UIUtil.TEXT_SECONDARY);
        statCorrect.setForeground(UIUtil.SUCCESS_TEXT);
        statIncorrect.setForeground(UIUtil.DANGER_TEXT);
        statUnanswered.setForeground(UIUtil.WARNING_TEXT);
        statTimeTaken.setForeground(UIUtil.PRIMARY);

        metricsGrid.add(createMetricCell("TOTAL QUESTIONS", statQuestions, statAttemptedSub));
        metricsGrid.add(createMetricCell("CORRECT", statCorrect, null));
        metricsGrid.add(createMetricCell("INCORRECT", statIncorrect, null));
        metricsGrid.add(createMetricCell("UNANSWERED", statUnanswered, null));
        metricsGrid.add(createMetricCell("TIME TAKEN", statTimeTaken, null));

        heroSurface.add(metricsGrid, BorderLayout.CENTER);
        return heroSurface;
    }

    private JPanel createMetricCell(String caption, JLabel valueLabel, JLabel optionalNote) {
        UIUtil.RoundedCardPanel cell = new UIUtil.RoundedCardPanel(new BorderLayout(0, 1));
        cell.setArc(10);
        cell.setCardBackground(UIUtil.SURFACE_ELEVATED);
        cell.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));

        JLabel capLabel = UIUtil.kickerLabel(caption, UIUtil.TEXT_SECONDARY);
        valueLabel.setFont(UIUtil.headingFont().deriveFont(16f));

        cell.add(capLabel, BorderLayout.NORTH);
        cell.add(valueLabel, BorderLayout.CENTER);
        if (optionalNote != null) {
            cell.add(optionalNote, BorderLayout.SOUTH);
        }
        return cell;
    }

    private JPanel buildBodyArea() {
        JPanel wrapper = new JPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        wrapper.setOpaque(false);

        UIUtil.RoundedCardPanel reviewContainer = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        reviewContainer.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        reviewContainer.add(UIUtil.numberedSectionHeader(
                "01",
                "Question-by-Question Review",
                "Inspect your answer against the correct key and explanation",
                null), BorderLayout.NORTH);

        reviewCardsStack.setLayout(new BoxLayout(reviewCardsStack, BoxLayout.Y_AXIS));
        reviewCardsStack.setBackground(UIUtil.SURFACE);

        JPanel scrollInner = new ViewportWidthPanel();
        scrollInner.setLayout(new BorderLayout());
        scrollInner.setBackground(UIUtil.SURFACE);
        scrollInner.add(reviewCardsStack, BorderLayout.NORTH);

        reviewScrollPane = new JScrollPane(
                scrollInner,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        reviewScrollPane.setBorder(null);
        reviewScrollPane.getViewport().setBackground(UIUtil.SURFACE);
        reviewScrollPane.getVerticalScrollBar().setUnitIncrement(16);

        reviewContainer.add(reviewScrollPane, BorderLayout.CENTER);

        wrapper.add(reviewContainer, BorderLayout.CENTER);
        wrapper.add(buildFeedbackSection(), BorderLayout.SOUTH);
        return wrapper;
    }

    private JPanel buildFeedbackSection() {
        UIUtil.RoundedCardPanel section = new UIUtil.RoundedCardPanel(new BorderLayout(0, 4));
        section.setCardBackground(UIUtil.SURFACE_ELEVATED);
        section.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_SM, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG));

        JPanel leftHdr = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        leftHdr.setOpaque(false);
        leftHdr.add(UIUtil.badge("02", UIUtil.WARNING_LIGHT, UIUtil.WARNING_TEXT));
        JLabel fbTitle = new JLabel("Evaluation & Feedback");
        fbTitle.setFont(UIUtil.labelFont());
        fbTitle.setForeground(UIUtil.TEXT);
        fbTitle.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));
        leftHdr.add(fbTitle);

        feedbackArea.setEditable(false);
        feedbackArea.setFocusable(false);
        feedbackArea.setRows(2);
        feedbackArea.setFont(UIUtil.smallFont());
        feedbackArea.setForeground(UIUtil.TEXT);
        feedbackArea.setLineWrap(true);
        feedbackArea.setWrapStyleWord(true);
        feedbackArea.setBackground(UIUtil.SURFACE_ELEVATED);
        feedbackArea.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));

        JScrollPane fbScroll = new JScrollPane(
                feedbackArea,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        fbScroll.setBorder(null);
        fbScroll.getViewport().setBackground(UIUtil.SURFACE_ELEVATED);
        fbScroll.setPreferredSize(new Dimension(200, 40));

        section.add(leftHdr, BorderLayout.NORTH);
        section.add(fbScroll, BorderLayout.CENTER);
        return section;
    }

    private JPanel buildFooter() {
        UIUtil.RoundedCardPanel footer = new UIUtil.RoundedCardPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        footer.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_SM, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG));

        JPanel leftActions = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        leftActions.setOpaque(false);

        JButton backBtn = UIUtil.withIcon(
                UIUtil.primaryButton("Available Quizzes"), UIUtil.IconType.QUIZ, 15, Color.WHITE);
        JButton historyBtn = UIUtil.withIcon(
                UIUtil.secondaryButton("View My Attempt History"), UIUtil.IconType.HISTORY, 14, UIUtil.TEXT);
        JButton homeBtn = UIUtil.withIcon(
                UIUtil.secondaryButton("Dashboard"), UIUtil.IconType.DASHBOARD, 14, UIUtil.TEXT);

        backBtn.addActionListener(e -> {
            dashboard.showCard("quizzes");
            dashboard.refreshStatistics();
        });

        historyBtn.addActionListener(e -> {
            dashboard.showCard("attempts");
            dashboard.refreshStatistics();
        });

        homeBtn.addActionListener(e -> {
            dashboard.showCard("home");
            dashboard.refreshStatistics();
        });

        leftActions.add(backBtn);
        leftActions.add(historyBtn);
        leftActions.add(homeBtn);

        footer.add(leftActions, BorderLayout.CENTER);
        return footer;
    }

    /**
     * Fills the result screen with calculated scores, per-question review cards, explanations, and feedback.
     */
    public void showResult(Result result, Quiz quiz, List<Question> questions, Map<Integer, Long> selected) {
        String title = (quiz != null && quiz.getTitle() != null && !quiz.getTitle().isBlank())
                ? quiz.getTitle()
                : (result.getQuizTitle() != null ? result.getQuizTitle() : "Assessment Result");
        quizTitleHeaderLabel.setText(title);

        if (result.getSubmittedAt() != null) {
            completionMetaLabel.setText("Submitted " + DATE_FORMAT.format(result.getSubmittedAt()));
        } else {
            completionMetaLabel.setText("Completed evaluation");
        }

        double pct = result.getPercentage();
        double passThreshold = resultService.getPassPercentage();
        result.setPassPercentage(passThreshold);
        boolean passed = result.isPassed(passThreshold);
        thresholdNoteLabel.setText("Pass mark: " + SystemSettingsService.formatPercentage(passThreshold) + "%");

        percentageLabel.setText(String.format("%.1f%%", pct));
        percentageLabel.setForeground(passed ? UIUtil.SUCCESS_TEXT : UIUtil.DANGER_TEXT);
        scoreHeroLabel.setText("Marks: " + result.getObtainedMarks() + " / " + result.getTotalMarks());
        percentageBar.setValue((int) Math.max(0, Math.min(100, Math.round(pct))));
        percentageBar.setForeground(passed ? UIUtil.SUCCESS : UIUtil.DANGER);

        heroSurface.setAccent(passed ? UIUtil.SUCCESS : UIUtil.DANGER, UIUtil.AccentPosition.LEFT);

        passFailBadgeSlot.removeAll();
        passFailBadgeSlot.add(UIUtil.badge(
                passed ? "PASSED" : "NEEDS IMPROVEMENT",
                passed ? UIUtil.SUCCESS_LIGHT : UIUtil.DANGER_LIGHT,
                passed ? UIUtil.SUCCESS_TEXT : UIUtil.DANGER_TEXT));
        passFailBadgeSlot.add(UIUtil.badge("SCHOLAR REPORT", UIUtil.WARNING_LIGHT, UIUtil.WARNING_TEXT));
        passFailBadgeSlot.revalidate();
        passFailBadgeSlot.repaint();

        int unanswered = Math.max(0, result.getTotalQuestions() - result.getAttemptedQuestions());
        statQuestions.setText(String.valueOf(result.getTotalQuestions()));
        statAttemptedSub.setText(result.getAttemptedQuestions() + " attempted");
        statCorrect.setText(String.valueOf(result.getCorrectAnswers()));
        statIncorrect.setText(String.valueOf(result.getIncorrectAnswers()));
        statUnanswered.setText(String.valueOf(unanswered));
        statTimeTaken.setText(result.getFormattedTimeTaken());

        // Populate Question-by-Question Review Cards
        reviewCardsStack.removeAll();
        List<Question> questionList = questions != null ? questions : Collections.emptyList();
        Map<Integer, Long> chosenMap = selected != null ? selected : Collections.emptyMap();

        if (questionList.isEmpty()) {
            reviewCardsStack.add(UIUtil.emptyState("No Questions Found",
                    "Question details could not be loaded for this attempt."));
        } else {
            int num = 1;
            for (Question q : questionList) {
                long chosen = chosenMap.getOrDefault(q.getId(), -1L);
                String yourAnswer = "Not Answered";
                boolean isCorrect = false;
                boolean attempted = false;

                for (Option opt : q.getOptions()) {
                    if (opt.getId() == chosen) {
                        yourAnswer = "(" + opt.getLetter() + ") " + opt.getOptionText();
                        isCorrect = opt.isCorrect();
                        attempted = true;
                    }
                }

                Option correctOpt = q.getCorrectOption();
                String correctAnswer = correctOpt == null
                        ? "-"
                        : "(" + correctOpt.getLetter() + ") " + correctOpt.getOptionText();
                String outcome = !attempted ? "SKIPPED" : (isCorrect ? "CORRECT" : "WRONG");

                reviewCardsStack.add(buildQuestionReviewCard(
                        num, q.getText(), yourAnswer, correctAnswer, outcome, q.getExplanation()));
                if (num < questionList.size()) {
                    reviewCardsStack.add(Box.createVerticalStrut(10));
                }
                num++;
            }
        }
        reviewCardsStack.revalidate();
        reviewCardsStack.repaint();
        if (reviewScrollPane != null) {
            reviewScrollPane.getVerticalScrollBar().setValue(0);
        }

        // Load Feedback
        StringBuilder fb = new StringBuilder();
        if (result.getFeedback() != null && !result.getFeedback().isBlank()) {
            fb.append("System Analysis: ").append(result.getFeedback());
        }
        try {
            List<Feedback> feedbackList = resultService.getFeedbackForResult(result.getId());
            if (!feedbackList.isEmpty()) {
                if (fb.length() > 0) {
                    fb.append("\n\n");
                }
                fb.append("Faculty & Creator Comments:");
                for (Feedback item : feedbackList) {
                    fb.append("\n• \"").append(item.getComment()).append("\" — by ")
                            .append(item.getCommentedByName());
                }
            }
        } catch (DatabaseException e) {
            fb.append("\n(Could not retrieve instructor feedback: ").append(e.getMessage()).append(")");
        }

        if (fb.length() == 0) {
            fb.append("No evaluation comments recorded.");
        }
        feedbackArea.setText(fb.toString());
        feedbackArea.setCaretPosition(0);
    }

    private JPanel buildQuestionReviewCard(int number, String questionText, String yourAnswer,
                                           String correctAnswer, String outcome, String explanation) {
        Color accent = "CORRECT".equals(outcome) ? UIUtil.SUCCESS
                : ("WRONG".equals(outcome) ? UIUtil.DANGER : UIUtil.WARNING);
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new GridBagLayout());
        card.setArc(12);
        card.setAccent(accent, UIUtil.AccentPosition.LEFT);
        card.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.NORTHWEST;

        // Top Row: Q# + Outcome Pill
        JPanel top = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        top.setOpaque(false);
        JPanel leftHdr = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        leftHdr.setOpaque(false);
        leftHdr.add(UIUtil.badge("Q" + number, UIUtil.WARNING_LIGHT, UIUtil.WARNING_TEXT));
        leftHdr.add(UIUtil.statusBadge(outcome));
        top.add(leftHdr, BorderLayout.WEST);

        gc.gridy = 0;
        gc.insets = new Insets(0, 0, 6, 0);
        card.add(top, gc);

        // Prompt
        JTextArea qArea = wrappedReadOnly(questionText, UIUtil.boldFont(), UIUtil.TEXT);
        gc.gridy = 1;
        gc.insets = new Insets(0, 0, 8, 0);
        card.add(qArea, gc);

        // Side-by-side Your Answer vs Correct Answer comparison
        JPanel answersRow = new JPanel(new GridLayout(1, 2, UIUtil.SPACE_SM, 0));
        answersRow.setOpaque(false);
        Color yourBg = "CORRECT".equals(outcome) ? UIUtil.SUCCESS_LIGHT
                : ("WRONG".equals(outcome) ? UIUtil.DANGER_LIGHT : UIUtil.WARNING_LIGHT);
        Color yourFg = "CORRECT".equals(outcome) ? UIUtil.SUCCESS_TEXT
                : ("WRONG".equals(outcome) ? UIUtil.DANGER_TEXT : UIUtil.WARNING_TEXT);
        answersRow.add(buildAnswerCompareBox("YOUR ANSWER", yourAnswer, yourBg, yourFg));
        answersRow.add(buildAnswerCompareBox("CORRECT ANSWER", correctAnswer, UIUtil.SUCCESS_LIGHT, UIUtil.SUCCESS_TEXT));

        gc.gridy = 2;
        gc.insets = new Insets(0, 0, 6, 0);
        card.add(answersRow, gc);

        // Explanation Callout
        String explText = (explanation != null && !explanation.isBlank())
                ? "Explanation: " + explanation
                : "Explanation: Not provided for this question.";
        JTextArea explArea = wrappedReadOnly(explText, UIUtil.smallFont(), UIUtil.TEXT_SECONDARY);
        gc.gridy = 3;
        gc.insets = new Insets(2, 0, 0, 0);
        card.add(explArea, gc);

        return card;
    }

    private JPanel buildAnswerCompareBox(String labelText, String answerText, Color bg, Color fg) {
        UIUtil.RoundedCardPanel box = new UIUtil.RoundedCardPanel(new BorderLayout(0, 2));
        box.setArc(8);
        box.setCardBackground(bg);
        box.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));

        JLabel lbl = UIUtil.kickerLabel(labelText, UIUtil.TEXT_SECONDARY);
        JTextArea val = wrappedReadOnly(answerText, UIUtil.smallBoldFont(), fg);
        box.add(lbl, BorderLayout.NORTH);
        box.add(val, BorderLayout.CENTER);
        return box;
    }

    private static JTextArea wrappedReadOnly(String text, Font font, Color fg) {
        JTextArea area = new JTextArea(text != null ? text : "");
        area.setFont(font);
        area.setForeground(fg);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setFocusable(false);
        area.setBorder(null);
        return area;
    }

    /** Tracks JScrollPane viewport width so review cards wrap cleanly without horizontal scroll. */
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
