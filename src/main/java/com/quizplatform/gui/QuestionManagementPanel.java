package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.exception.QuizNotFoundException;
import com.quizplatform.model.Option;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizCreator;
import com.quizplatform.model.QuizStatus;
import com.quizplatform.model.Role;
import com.quizplatform.service.QuizService;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumnModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

/**
 * Scholar Studio Quiz Creator screen: add, update, and delete questions with
 * options A-D, marks, correct answer indicator, and review explanation.
 */
public class QuestionManagementPanel extends JPanel {

    private final QuizCreatorDashboard dashboard;
    private final int creatorId;
    private final QuizService quizService = new QuizService();

    // ---- Quiz selector ----
    private final JComboBox<String> quizCombo = new JComboBox<>();
    private final JPanel statusBadgeSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    private final JLabel lockBannerLabel = new JLabel(" ");
    private List<Quiz> quizList = new ArrayList<>();
    private Quiz currentQuiz;

    // ---- Questions table ----
    private final DefaultTableModel tableModel =
            UIUtil.emptyModel("ID", "Question Text", "Marks", "Correct Answer");
    private final JTable table = UIUtil.readOnlyTable(tableModel);
    private final CardLayout questionsCardLayout = new CardLayout();
    private final JPanel questionsContainer = new JPanel(questionsCardLayout);
    private List<Question> questions = new ArrayList<>();
    private int selectedQuestionId = -1;

    // ---- Question form ----
    private final JTextArea questionArea = new JTextArea(3, 30);
    private final JTextField marksField = new JTextField("1", 6);
    private final JTextField[] optionFields = {
            new JTextField(28), new JTextField(28), new JTextField(28), new JTextField(28)};
    private final JRadioButton[] correctButtons = {
            new JRadioButton("A"), new JRadioButton("B"),
            new JRadioButton("C"), new JRadioButton("D")};
    private final UIUtil.RoundedCardPanel[] optionCards = new UIUtil.RoundedCardPanel[4];
    private final ButtonGroup correctGroup = new ButtonGroup();
    private final JTextField explanationField = new JTextField(30);

    // ---- Action buttons ----
    private final JButton addButton = UIUtil.withIcon(
            UIUtil.tealButton("Add Question"), UIUtil.IconType.CREATE, 14, Color.WHITE);
    private final JButton updateButton = UIUtil.withIcon(
            UIUtil.primaryButton("Update Question"), UIUtil.IconType.CHECK, 14, Color.WHITE);
    private final JButton deleteButton = UIUtil.withIcon(
            UIUtil.dangerButton("Delete Question"), UIUtil.IconType.CLOSE, 13, Color.WHITE);

    public QuestionManagementPanel(QuizCreatorDashboard dashboard, QuizCreator creator) {
        this.dashboard = dashboard;
        this.creatorId = creator.getId();
        setLayout(new BorderLayout(0, UIUtil.SPACE_MD));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        add(buildHeaderAndSelector(), BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                buildQuestionListCard(),
                buildQuestionEditorCard());
        split.setResizeWeight(0.46);
        split.setBorder(null);
        split.setBackground(UIUtil.BACKGROUND);
        add(split, BorderLayout.CENTER);
        add(buildActionBar(), BorderLayout.SOUTH);

        quizCombo.addActionListener(e -> loadSelectedQuiz());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                fillFormFromSelection();
            }
        });

        configureTable();
        refreshQuizSelector();
    }

    private JPanel buildHeaderAndSelector() {
        UIUtil.RoundedCardPanel surface = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        surface.setAccent(UIUtil.CREATOR_TEAL, UIUtil.AccentPosition.LEFT);
        surface.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        statusBadgeSlot.setOpaque(false);
        surface.add(UIUtil.numberedSectionHeader(
                "01",
                "Question & Option Studio",
                "Author four-choice questions, marks, answer keys, and explanations",
                statusBadgeSlot), BorderLayout.NORTH);

        JPanel selectorRow = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        selectorRow.setOpaque(false);

        JPanel left = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        left.setOpaque(false);
        left.add(UIUtil.fieldLabel("Target Quiz:"), BorderLayout.WEST);

        UIUtil.styleCombo(quizCombo);
        quizCombo.setPreferredSize(new Dimension(320, UIUtil.INPUT_HEIGHT));
        left.add(quizCombo, BorderLayout.CENTER);

        JButton reloadBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Reload"), UIUtil.IconType.REFRESH, 13, UIUtil.TEXT);
        reloadBtn.addActionListener(e -> loadSelectedQuiz());

        lockBannerLabel.setFont(UIUtil.smallBoldFont());
        lockBannerLabel.setForeground(UIUtil.WARNING_TEXT);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, UIUtil.SPACE_MD, 0));
        right.setOpaque(false);
        right.add(lockBannerLabel);
        right.add(reloadBtn);

        selectorRow.add(left, BorderLayout.CENTER);
        selectorRow.add(right, BorderLayout.EAST);
        surface.add(selectorRow, BorderLayout.SOUTH);

        return surface;
    }

    private JPanel buildQuestionListCard() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setMinimumSize(new Dimension(280, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        card.add(UIUtil.sectionHeader("Question Bank", "Click a question to inspect or edit"), BorderLayout.NORTH);

        JScrollPane tableScroll = UIUtil.scroll(table);

        JPanel empty = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.QUESTIONS, 28, UIUtil.TEXT_SUBTLE),
                "No Questions Yet",
                "Use the editor on the right to add questions (options A-D).");

        questionsContainer.setOpaque(false);
        questionsContainer.add(tableScroll, "table");
        questionsContainer.add(empty, "empty");
        questionsCardLayout.show(questionsContainer, "empty");

        card.add(questionsContainer, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildQuestionEditorCard() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setMinimumSize(new Dimension(320, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        card.add(UIUtil.numberedSectionHeader(
                "02",
                "Question & Options Editor",
                "Select radio button A-D to mark the correct answer",
                null), BorderLayout.NORTH);

        JPanel form = new UIUtil.ViewportWidthPanel();
        form.setLayout(new GridBagLayout());
        form.setBackground(UIUtil.SURFACE);

        UIUtil.styleTextArea(questionArea);
        JScrollPane qScroll = new JScrollPane(questionArea);
        qScroll.setBorder(BorderFactory.createLineBorder(UIUtil.BORDER_STRONG, 1));
        qScroll.setPreferredSize(new Dimension(260, 48));
        qScroll.setMinimumSize(new Dimension(120, 46));

        UIUtil.styleField(marksField);
        marksField.setPreferredSize(new Dimension(96, UIUtil.INPUT_HEIGHT));

        UIUtil.styleField(explanationField);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.NORTHWEST;

        gc.gridy = 0;
        gc.insets = new Insets(0, 0, 2, 0);
        form.add(UIUtil.fieldLabel("Question Text"), gc);
        gc.gridy = 1;
        gc.insets = new Insets(0, 0, 5, 0);
        form.add(qScroll, gc);

        JPanel marksRow = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        marksRow.setBackground(UIUtil.SURFACE);
        marksRow.add(UIUtil.fieldLabel("Marks Value:"));
        marksRow.add(marksField);
        gc.gridy = 2;
        gc.insets = new Insets(0, 0, 5, 0);
        form.add(marksRow, gc);

        gc.gridy = 3;
        gc.insets = new Insets(0, 0, 3, 0);
        form.add(UIUtil.fieldLabel("Answer Choices (Mark A-D for correct key)"), gc);

        for (int i = 0; i < 4; i++) {
            UIUtil.RoundedCardPanel optRow = new UIUtil.RoundedCardPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
            optRow.setArc(10);
            optRow.setBorder(BorderFactory.createEmptyBorder(3, 8, 3, 8));

            correctButtons[i].setFont(UIUtil.labelFont());
            correctButtons[i].setOpaque(false);
            correctButtons[i].setFocusPainted(false);
            correctButtons[i].addActionListener(e -> syncRadioCardHighlights());
            correctGroup.add(correctButtons[i]);

            UIUtil.styleField(optionFields[i]);
            optionFields[i].setPreferredSize(new Dimension(200, 32));
            optionFields[i].setMinimumSize(new Dimension(120, 32));
            optRow.add(correctButtons[i], BorderLayout.WEST);
            optRow.add(optionFields[i], BorderLayout.CENTER);
            optionCards[i] = optRow;

            gc.gridy = 4 + i;
            gc.insets = new Insets(0, 0, 4, 0);
            form.add(optRow, gc);
        }
        correctButtons[0].setSelected(true);
        syncRadioCardHighlights();

        gc.gridy = 8;
        gc.insets = new Insets(2, 0, 2, 0);
        form.add(UIUtil.fieldLabel("Explanation (Optional, shown in student review)"), gc);
        gc.gridy = 9;
        gc.insets = new Insets(0, 0, 4, 0);
        form.add(explanationField, gc);

        JPanel northWrap = new UIUtil.ViewportWidthPanel();
        northWrap.setLayout(new BorderLayout());
        northWrap.setBackground(UIUtil.SURFACE);
        northWrap.add(form, BorderLayout.NORTH);

        JScrollPane scroll = UIUtil.verticalScroll(northWrap);
        scroll.getViewport().setBackground(UIUtil.SURFACE);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildActionBar() {
        JPanel bar = new JPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        bar.setBackground(UIUtil.SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_SM, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG)));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        left.setBackground(UIUtil.SURFACE);

        JButton clear = UIUtil.secondaryButton("Clear Form");
        addButton.addActionListener(e -> addQuestion());
        updateButton.addActionListener(e -> updateQuestion());
        deleteButton.addActionListener(e -> deleteQuestion());
        clear.addActionListener(e -> clearForm());

        left.add(addButton);
        left.add(updateButton);
        left.add(clear);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.setBackground(UIUtil.SURFACE);
        right.add(deleteButton);

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private void configureTable() {
        table.setRowHeight(36);
        TableColumnModel cols = table.getColumnModel();
        cols.getColumn(0).setPreferredWidth(44);
        cols.getColumn(0).setMaxWidth(56);
        cols.getColumn(0).setCellRenderer(UIUtil.monoCellRenderer());

        cols.getColumn(1).setPreferredWidth(185);
        cols.getColumn(2).setPreferredWidth(68);
        cols.getColumn(2).setCellRenderer(UIUtil.centeredCellRenderer());
        cols.getColumn(3).setPreferredWidth(120);
    }

    public void refreshQuizSelector() {
        refreshQuizSelector(false);
    }

    public void refreshQuizSelector(boolean preserveSelection) {
        int targetQuizId = (preserveSelection && currentQuiz != null) ? currentQuiz.getId() : -1;
        refreshQuizSelectorInternal(targetQuizId, !preserveSelection);
    }

    private void refreshQuizSelectorInternal(int targetQuizId, boolean forceReload) {
        try {
            quizList = quizService.getQuizzesByCreator(creatorId);
            var listeners = quizCombo.getActionListeners();
            for (var l : listeners) {
                quizCombo.removeActionListener(l);
            }
            try {
                quizCombo.removeAllItems();
                int targetIndex = 0;
                for (int i = 0; i < quizList.size(); i++) {
                    Quiz quiz = quizList.get(i);
                    quizCombo.addItem("#" + quiz.getId() + " - " + quiz.getTitle()
                            + " [" + quiz.getStatus().name() + "]");
                    if (quiz.getId() == targetQuizId) {
                        targetIndex = i;
                    }
                }
                if (!quizList.isEmpty()) {
                    quizCombo.setSelectedIndex(targetIndex);
                    currentQuiz = quizList.get(targetIndex);
                } else {
                    currentQuiz = null;
                    tableModel.setRowCount(0);
                    questionsCardLayout.show(questionsContainer, "empty");
                    updateStatusIndicators();
                }
            } finally {
                for (var l : listeners) {
                    quizCombo.addActionListener(l);
                }
            }
            if (currentQuiz != null && forceReload) {
                loadSelectedQuiz();
            } else if (currentQuiz != null) {
                updateStatusIndicators();
            }
        } catch (DatabaseException e) {
            JOptionPane.showMessageDialog(this, "Could not load quizzes:\n" + e.getMessage(),
                    "Database error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public void loadQuiz(int quizId) {
        refreshQuizSelectorInternal(quizId, true);
    }

    private void updateStatusIndicators() {
        statusBadgeSlot.removeAll();
        if (currentQuiz == null) {
            statusBadgeSlot.add(UIUtil.badge("No Quiz", UIUtil.SURFACE_ELEVATED, UIUtil.TEXT_MUTED));
            lockBannerLabel.setText("Create a quiz first before authoring questions.");
            lockBannerLabel.setIcon(null);
            setEditorEnabled(false);
        } else {
            statusBadgeSlot.add(UIUtil.statusBadge(currentQuiz.getStatus().name()));
            boolean editable = currentQuiz.getStatus() == QuizStatus.DRAFT
                    || currentQuiz.getStatus() == QuizStatus.REJECTED;
            setEditorEnabled(editable);
            if (editable) {
                lockBannerLabel.setText("Editable (" + currentQuiz.getTotalMarks() + " total marks)");
                lockBannerLabel.setForeground(UIUtil.SUCCESS_TEXT);
                lockBannerLabel.setIcon(null);
            } else {
                lockBannerLabel.setText("Read-only while " + currentQuiz.getStatus().getLabel());
                lockBannerLabel.setForeground(UIUtil.WARNING_TEXT);
                lockBannerLabel.setIcon(UIUtil.vectorIcon(UIUtil.IconType.LOCK, 13, UIUtil.WARNING));
            }
        }
        statusBadgeSlot.revalidate();
        statusBadgeSlot.repaint();
    }

    private void setEditorEnabled(boolean enabled) {
        addButton.setEnabled(enabled);
        updateButton.setEnabled(enabled);
        deleteButton.setEnabled(enabled);
    }

    private void loadSelectedQuiz() {
        int index = quizCombo.getSelectedIndex();
        if (index < 0 || index >= quizList.size()) {
            currentQuiz = null;
            tableModel.setRowCount(0);
            questionsCardLayout.show(questionsContainer, "empty");
            updateStatusIndicators();
            return;
        }
        currentQuiz = quizList.get(index);
        updateStatusIndicators();
        try {
            questions = quizService.getQuestionsForAuthoring(currentQuiz.getId(), creatorId, Role.QUIZ_CREATOR);
            tableModel.setRowCount(0);
            for (Question question : questions) {
                Option correct = question.getCorrectOption();
                tableModel.addRow(new Object[]{
                        "#" + question.getId(),
                        question.getText(),
                        question.getMarks() + " pt",
                        correct == null ? "-" : "(" + correct.getLetter() + ") " + correct.getOptionText()
                });
            }
            questionsCardLayout.show(questionsContainer, questions.isEmpty() ? "empty" : "table");
            clearForm();
        } catch (InvalidQuizException | QuizNotFoundException | DatabaseException e) {
            JOptionPane.showMessageDialog(this, "Could not load questions:\n" + e.getMessage(),
                    "Database error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void fillFormFromSelection() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= questions.size()) {
            return;
        }
        Question selected = questions.get(row);
        selectedQuestionId = selected.getId();
        questionArea.setText(selected.getText());
        marksField.setText(String.valueOf(selected.getMarks()));
        explanationField.setText(selected.getExplanation() == null ? "" : selected.getExplanation());
        for (int i = 0; i < 4; i++) {
            optionFields[i].setText("");
            correctButtons[i].setSelected(false);
        }
        for (Option option : selected.getOptions()) {
            int index = option.getOptionOrder() - 1;
            if (index >= 0 && index < 4) {
                optionFields[index].setText(option.getOptionText());
                if (option.isCorrect()) {
                    correctButtons[index].setSelected(true);
                }
            }
        }
        syncRadioCardHighlights();
    }

    private void syncRadioCardHighlights() {
        for (int i = 0; i < optionCards.length; i++) {
            UIUtil.RoundedCardPanel card = optionCards[i];
            if (card == null) continue;
            boolean sel = correctButtons[i].isSelected();
            card.setCardBackground(sel ? UIUtil.SUCCESS_LIGHT : UIUtil.SURFACE);
            card.setBorderColor(sel ? UIUtil.SUCCESS : UIUtil.BORDER);
            correctButtons[i].setForeground(sel ? UIUtil.SUCCESS_TEXT : UIUtil.TEXT);
        }
    }

    private Question buildQuestionFromForm(int questionId) throws InvalidQuizException {
        if (currentQuiz == null) {
            throw new InvalidQuizException("Please select a quiz first before authoring questions.");
        }
        int marks;
        try {
            marks = Integer.parseInt(marksField.getText().trim());
        } catch (NumberFormatException e) {
            throw new InvalidQuizException("Marks must be a whole positive integer.");
        }

        String text = questionArea.getText().trim();
        if (text.isEmpty()) {
            throw new InvalidQuizException("Question text cannot be blank.");
        }

        int correctIndex = -1;
        List<String> optionTexts = new ArrayList<>(4);
        for (int i = 0; i < 4; i++) {
            if (correctButtons[i].isSelected()) {
                correctIndex = i;
            }
            optionTexts.add(optionFields[i].getText());
        }
        return buildQuestion(currentQuiz.getId(), questionId, text, marks,
                explanationField.getText(), optionTexts, correctIndex);
    }

    /**
     * Builds a Question with its options and exactly one correct option.
     * Extracted as a pure helper so all A-D positions can be unit tested directly.
     */
    public static Question buildQuestion(int quizId, int questionId, String text, int marks,
                                         String explanation, List<String> optionTexts,
                                         int correctIndex) throws InvalidQuizException {
        if (text == null || text.trim().isEmpty()) {
            throw new InvalidQuizException("Question text cannot be blank.");
        }
        if (marks <= 0) {
            throw new InvalidQuizException("Question marks must be between 1 and 100.");
        }
        if (optionTexts == null || correctIndex < 0 || correctIndex >= optionTexts.size()) {
            throw new InvalidQuizException("Please select the correct answer option (A-D).");
        }
        String selectedOptText = optionTexts.get(correctIndex);
        if (selectedOptText == null || selectedOptText.trim().isEmpty()) {
            throw new InvalidQuizException("The selected correct answer option ("
                    + (char) ('A' + correctIndex) + ") must not be empty.");
        }

        Question question = new Question(text.trim(), marks, explanation == null ? "" : explanation.trim());
        question.setId(questionId);
        question.setQuizId(quizId);

        for (int i = 0; i < optionTexts.size(); i++) {
            String raw = optionTexts.get(i);
            String optText = raw == null ? "" : raw.trim();
            if (!optText.isEmpty()) {
                question.addOption(new Option(optText, i + 1, i == correctIndex));
            }
        }
        return question;
    }

    private void addQuestion() {
        if (currentQuiz == null) {
            JOptionPane.showMessageDialog(this, "Select a quiz first.", "No Selection",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            Question question = buildQuestionFromForm(0);
            quizService.addQuestion(question, creatorId, Role.QUIZ_CREATOR);
            JOptionPane.showMessageDialog(this, "Question added successfully.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            clearForm();
            loadSelectedQuiz();
            dashboard.onQuestionsChanged();
        } catch (InvalidQuizException | QuizNotFoundException | DatabaseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Could Not Add Question",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateQuestion() {
        if (selectedQuestionId <= 0) {
            JOptionPane.showMessageDialog(this, "Select a question in the table first.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            Question question = buildQuestionFromForm(selectedQuestionId);
            quizService.updateQuestion(question, creatorId, Role.QUIZ_CREATOR);
            JOptionPane.showMessageDialog(this, "Question updated successfully.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            clearForm();
            loadSelectedQuiz();
            dashboard.onQuestionsChanged();
        } catch (InvalidQuizException | QuizNotFoundException | DatabaseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Could Not Update Question",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteQuestion() {
        if (selectedQuestionId <= 0 || currentQuiz == null) {
            JOptionPane.showMessageDialog(this, "Select a question in the table first.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!UIUtil.confirm(this, "Delete selected question #" + selectedQuestionId + "?")) {
            return;
        }
        try {
            quizService.deleteQuestion(selectedQuestionId, currentQuiz.getId(), creatorId, Role.QUIZ_CREATOR);
            JOptionPane.showMessageDialog(this, "Question deleted.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            clearForm();
            loadSelectedQuiz();
            dashboard.onQuestionsChanged();
        } catch (InvalidQuizException | QuizNotFoundException | DatabaseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Delete failed",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void clearForm() {
        selectedQuestionId = -1;
        questionArea.setText("");
        marksField.setText("1");
        explanationField.setText("");
        for (int i = 0; i < 4; i++) {
            optionFields[i].setText("");
        }
        correctButtons[0].setSelected(true);
        syncRadioCardHighlights();
        table.clearSelection();
    }
}
