package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.model.Participant;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizStatus;
import com.quizplatform.service.QuizService;
import com.quizplatform.service.SystemSettingsService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Scholar Studio 2.0 responsive card-grid participant quiz discovery panel.
 * Displays 2-3 columns of approved quiz cards with metadata chips and Start Quiz CTA.
 */
public class QuizSelectionPanel extends JPanel {

    private final ParticipantDashboard dashboard;
    private final QuizService quizService = new QuizService();
    private final SystemSettingsService settingsService = new SystemSettingsService();

    private final JTextField searchField = new JTextField(22);
    private final JButton clearSearchButton = UIUtil.compactSecondaryButton("Clear");
    private final JPanel availabilityBadgeSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));

    private final JPanel cardsGridPanel = new JPanel();
    private final CardLayout catalogCardLayout = new CardLayout();
    private final JPanel catalogContentContainer = new JPanel(catalogCardLayout);
    private final JLabel catalogLoadErrorLabel = new JLabel(" ");

    private List<Quiz> allQuizzes = new ArrayList<>();
    private List<Quiz> filteredQuizzes = new ArrayList<>();
    private final Map<Integer, Integer> questionCounts = new HashMap<>();
    private int currentColumns = 2;

    public QuizSelectionPanel(ParticipantDashboard dashboard, Participant participant) {
        this.dashboard = dashboard;
        setLayout(new BorderLayout(0, UIUtil.SPACE_MD));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        add(buildHeaderSurface(), BorderLayout.NORTH);
        add(buildCatalogArea(), BorderLayout.CENTER);

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                applyFilter();
            }
        });

        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int targetCols = getWidth() >= 1040 ? 3 : 2;
                if (targetCols != currentColumns) {
                    currentColumns = targetCols;
                    rebuildQuizCards();
                }
            }
        });

        refreshTable();
    }

    private JPanel buildHeaderSurface() {
        UIUtil.RoundedCardPanel surface = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        surface.setAccent(UIUtil.ACCENT, UIUtil.AccentPosition.LEFT);
        surface.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        availabilityBadgeSlot.setOpaque(false);
        updateAvailabilityBadge(0, 0, false);

        surface.add(UIUtil.numberedSectionHeader(
                "01",
                "Explore Approved Quizzes",
                "Choose a timed assessment card below to inspect metrics and begin",
                availabilityBadgeSlot), BorderLayout.NORTH);

        JPanel toolbar = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        toolbar.setOpaque(false);

        JPanel searchLeft = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        searchLeft.setOpaque(false);

        JLabel searchLbl = new JLabel("Search Catalog",
                UIUtil.vectorIcon(UIUtil.IconType.SEARCH, 14, UIUtil.TEXT_SECONDARY),
                SwingConstants.LEFT);
        searchLbl.setIconTextGap(6);
        searchLbl.setFont(UIUtil.labelFont());
        searchLbl.setForeground(UIUtil.TEXT_SECONDARY);

        UIUtil.styleField(searchField);
        searchField.setPreferredSize(new Dimension(260, UIUtil.INPUT_HEIGHT));
        searchField.setToolTipText("Filter by quiz title, description, or creator");

        searchLeft.add(searchLbl, BorderLayout.WEST);
        searchLeft.add(searchField, BorderLayout.CENTER);

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, UIUtil.SPACE_SM, 0));
        rightBtns.setOpaque(false);

        clearSearchButton.setEnabled(false);
        clearSearchButton.addActionListener(e -> {
            searchField.setText("");
            searchField.requestFocusInWindow();
        });

        JButton refreshBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Refresh"), UIUtil.IconType.REFRESH, 13, UIUtil.TEXT);
        refreshBtn.addActionListener(e -> {
            searchField.setText("");
            refreshTable();
        });

        catalogLoadErrorLabel.setFont(UIUtil.smallFont());
        catalogLoadErrorLabel.setForeground(UIUtil.DANGER_TEXT);

        rightBtns.add(catalogLoadErrorLabel);
        rightBtns.add(clearSearchButton);
        rightBtns.add(refreshBtn);

        toolbar.add(searchLeft, BorderLayout.CENTER);
        toolbar.add(rightBtns, BorderLayout.EAST);
        surface.add(toolbar, BorderLayout.SOUTH);

        return surface;
    }

    private JPanel buildCatalogArea() {
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);

        JPanel scrollInner = new UIUtil.ViewportWidthPanel();
        scrollInner.setLayout(new BorderLayout());
        scrollInner.setBackground(UIUtil.BACKGROUND);
        cardsGridPanel.setBackground(UIUtil.BACKGROUND);
        scrollInner.add(cardsGridPanel, BorderLayout.NORTH);

        JScrollPane cardsScroll = UIUtil.verticalScroll(scrollInner);

        JPanel noQuizzesState = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.QUIZ, 30, UIUtil.TEXT_SUBTLE),
                "No approved quizzes available",
                "Approved assessments will appear here once published by an administrator.");

        JPanel noMatchesState = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.SEARCH, 30, UIUtil.TEXT_SUBTLE),
                "No quizzes match your search",
                "Clear the filter or try another keyword or creator name.");

        catalogContentContainer.setOpaque(false);
        catalogContentContainer.add(cardsScroll, "cards");
        catalogContentContainer.add(noQuizzesState, "empty");
        catalogContentContainer.add(noMatchesState, "noMatches");
        catalogCardLayout.show(catalogContentContainer, "empty");

        wrapper.add(catalogContentContainer, BorderLayout.CENTER);
        return wrapper;
    }

    public void refreshTable() {
        catalogLoadErrorLabel.setText(" ");
        try {
            allQuizzes = quizService.getApprovedQuizzes();
            questionCounts.clear();
            for (Quiz quiz : allQuizzes) {
                try {
                    questionCounts.put(quiz.getId(), quizService.getQuestionsForQuiz(quiz.getId()).size());
                } catch (DatabaseException ignored) {
                    questionCounts.put(quiz.getId(), 0);
                }
            }
            applyFilter();
        } catch (DatabaseException e) {
            catalogLoadErrorLabel.setText("Database unavailable");
            updateAvailabilityBadge(0, 0, false);
            catalogCardLayout.show(catalogContentContainer, "empty");
            JOptionPane.showMessageDialog(this, "Could not load quizzes:\n" + e.getMessage(),
                    "Database error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void applyFilter() {
        String filter = searchField.getText().trim().toLowerCase();
        clearSearchButton.setEnabled(!filter.isEmpty());

        filteredQuizzes = allQuizzes.stream()
                .filter(q -> filter.isEmpty()
                        || q.getTitle().toLowerCase().contains(filter)
                        || (q.getDescription() != null && q.getDescription().toLowerCase().contains(filter))
                        || (q.getCreatorName() != null && q.getCreatorName().toLowerCase().contains(filter)))
                .toList();

        updateAvailabilityBadge(filteredQuizzes.size(), allQuizzes.size(), !filter.isEmpty());

        if (allQuizzes.isEmpty()) {
            catalogCardLayout.show(catalogContentContainer, "empty");
        } else if (filteredQuizzes.isEmpty()) {
            catalogCardLayout.show(catalogContentContainer, "noMatches");
        } else {
            rebuildQuizCards();
            catalogCardLayout.show(catalogContentContainer, "cards");
        }
    }

    private void rebuildQuizCards() {
        cardsGridPanel.removeAll();
        if (filteredQuizzes.isEmpty()) {
            cardsGridPanel.revalidate();
            cardsGridPanel.repaint();
            return;
        }

        int cols = getWidth() > 0 && getWidth() < 1040 ? 2 : currentColumns;
        cardsGridPanel.setLayout(new GridLayout(0, cols, UIUtil.SPACE_MD, UIUtil.SPACE_MD));

        double passPct = settingsService.getPassPercentage();
        String passLabel = SystemSettingsService.formatPercentage(passPct) + "% Pass";

        for (Quiz quiz : filteredQuizzes) {
            cardsGridPanel.add(buildQuizCard(quiz, passLabel));
        }

        // Fill trailing slots in last row cleanly when odd number of cards
        int remainder = filteredQuizzes.size() % cols;
        if (remainder != 0) {
            for (int i = 0; i < cols - remainder; i++) {
                JPanel filler = new JPanel();
                filler.setOpaque(false);
                cardsGridPanel.add(filler);
            }
        }

        cardsGridPanel.revalidate();
        cardsGridPanel.repaint();
    }

    private JPanel buildQuizCard(Quiz quiz, String passLabel) {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setAccent(UIUtil.ACCENT, UIUtil.AccentPosition.TOP);
        card.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        // Top row: status pill + author/id tag
        JPanel topRow = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        topRow.setOpaque(false);
        QuizStatus status = quiz.getStatus() != null ? quiz.getStatus() : QuizStatus.APPROVED;
        String badgeText = quiz.getTotalMarks() > 0 ? status.getLabel() : "Pending Marks";
        topRow.add(UIUtil.statusBadge(badgeText), BorderLayout.WEST);

        String creator = quiz.getCreatorName() != null && !quiz.getCreatorName().isBlank()
                ? quiz.getCreatorName() : "Faculty";
        JLabel authorLbl = UIUtil.mutedLabel("By " + creator);
        topRow.add(authorLbl, BorderLayout.EAST);

        // Middle: Title + description snippet + metadata chips
        JPanel center = new JPanel(new GridBagLayout());
        center.setOpaque(false);
        GridBagConstraints cc = new GridBagConstraints();
        cc.gridx = 0;
        cc.weightx = 1.0;
        cc.fill = GridBagConstraints.HORIZONTAL;
        cc.anchor = GridBagConstraints.NORTHWEST;

        JTextArea titleArea = new JTextArea(quiz.getTitle() != null ? quiz.getTitle() : "Untitled Quiz");
        titleArea.setFont(UIUtil.headingFont());
        titleArea.setForeground(UIUtil.TEXT);
        titleArea.setOpaque(false);
        titleArea.setLineWrap(true);
        titleArea.setWrapStyleWord(true);
        titleArea.setEditable(false);
        titleArea.setFocusable(false);
        titleArea.setBorder(null);

        String rawDesc = quiz.getDescription() != null && !quiz.getDescription().isBlank()
                ? quiz.getDescription().trim()
                : "Timed multiple-choice evaluation covering core Java concepts.";
        String snippet = rawDesc.length() > 110 ? rawDesc.substring(0, 107) + "..." : rawDesc;
        JTextArea descArea = new JTextArea(snippet);
        descArea.setFont(UIUtil.smallFont());
        descArea.setForeground(UIUtil.TEXT_SECONDARY);
        descArea.setOpaque(false);
        descArea.setLineWrap(true);
        descArea.setWrapStyleWord(true);
        descArea.setEditable(false);
        descArea.setFocusable(false);
        descArea.setBorder(null);

        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        chips.setOpaque(false);
        int qCount = questionCounts.getOrDefault(quiz.getId(), 0);
        chips.add(UIUtil.badge(quiz.getDurationMinutes() + " min", UIUtil.SURFACE_ELEVATED, UIUtil.TEXT));
        chips.add(UIUtil.badge(qCount + " Qs", UIUtil.ACCENT_SOFT, UIUtil.ACCENT_HOVER));
        chips.add(UIUtil.badge(quiz.getTotalMarks() + " Marks", UIUtil.WARNING_LIGHT, UIUtil.WARNING_TEXT));
        chips.add(UIUtil.badge(passLabel, UIUtil.SUCCESS_LIGHT, UIUtil.SUCCESS_TEXT));

        cc.gridy = 0;
        cc.insets = new Insets(2, 0, 4, 0);
        center.add(titleArea, cc);

        cc.gridy = 1;
        cc.insets = new Insets(0, 0, 8, 0);
        center.add(descArea, cc);

        cc.gridy = 2;
        cc.insets = new Insets(0, 0, 4, 0);
        center.add(chips, cc);

        // Footer CTA
        JButton startBtn = UIUtil.withIcon(
                UIUtil.primaryButton("Start Quiz"), UIUtil.IconType.ARROW_RIGHT, 14, Color.WHITE);
        startBtn.setHorizontalTextPosition(SwingConstants.LEFT);
        startBtn.addActionListener(e -> confirmAndStartQuiz(quiz));

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        footer.add(startBtn, BorderLayout.CENTER);

        card.add(topRow, BorderLayout.NORTH);
        card.add(center, BorderLayout.CENTER);
        card.add(footer, BorderLayout.SOUTH);
        return card;
    }

    private void updateAvailabilityBadge(int shown, int total, boolean filtering) {
        availabilityBadgeSlot.removeAll();
        if (total == 0) {
            availabilityBadgeSlot.add(UIUtil.badge("0 Available", UIUtil.SURFACE_ELEVATED, UIUtil.TEXT_SECONDARY));
        } else if (filtering) {
            availabilityBadgeSlot.add(UIUtil.badge(
                    shown + " of " + total + " Matching", UIUtil.ACCENT_SOFT, UIUtil.ACCENT_HOVER));
        } else {
            availabilityBadgeSlot.add(UIUtil.badge(
                    total + (total == 1 ? " Quiz Ready" : " Quizzes Ready"),
                    UIUtil.SUCCESS_LIGHT,
                    UIUtil.SUCCESS_TEXT));
        }
        availabilityBadgeSlot.revalidate();
        availabilityBadgeSlot.repaint();
    }

    private void confirmAndStartQuiz(Quiz quiz) {
        String message = "Ready to start quiz:\n\n"
                + "• Title: " + quiz.getTitle() + "\n"
                + "• Duration: " + quiz.getDurationMinutes() + " minutes\n"
                + "• Total Marks: " + quiz.getTotalMarks() + "\n\n"
                + "Instructions:\n"
                + "1. The countdown timer starts immediately once you confirm.\n"
                + "2. Questions can be navigated via the Question Navigator or Previous/Next buttons.\n"
                + "3. The quiz will auto-submit when the countdown timer reaches 00:00.\n\n"
                + "Do you wish to begin now?";

        if (UIUtil.confirm(this, message)) {
            dashboard.startQuiz(quiz);
        }
    }
}
