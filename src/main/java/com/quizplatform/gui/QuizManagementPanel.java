package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.exception.QuizNotFoundException;
import com.quizplatform.model.Option;
import com.quizplatform.model.Question;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizStatus;
import com.quizplatform.model.Role;
import com.quizplatform.service.QuizService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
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
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

/**
 * Scholar Studio Admin screen: Quiz approval workflow.
 * Inspect submitted quizzes, review structured question cards, and approve or reject.
 */
public class QuizManagementPanel extends JPanel {

    private final QuizService quizService = new QuizService();

    private final JComboBox<String> statusFilterCombo = new JComboBox<>(new String[]{
            "ALL STATUSES", "PENDING_APPROVAL", "APPROVED", "REJECTED", "DRAFT"
    });
    private final JPanel countBadgeSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));

    private final DefaultTableModel tableModel = UIUtil.emptyModel(
            "ID", "Quiz Title", "Duration", "Marks", "Status");
    private final JTable table = UIUtil.readOnlyTable(tableModel);
    private final CardLayout catalogLayout = new CardLayout();
    private final JPanel catalogContainer = new JPanel(catalogLayout);

    // ---- Inspector panel ----
    private final CardLayout inspectorLayout = new CardLayout();
    private final JPanel inspectorContainer = new JPanel(inspectorLayout);
    private final JPanel inspectorBadgeSlot = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private final JTextArea inspectorTitleArea = createWrappedArea(true);
    private final JTextArea inspectorDescArea = createWrappedArea(false);
    private final JLabel inspectorAuthorValue = new JLabel("-");
    private final JLabel inspectorDurationValue = new JLabel("-");
    private final JLabel inspectorMarksValue = new JLabel("-");
    private final JLabel inspectorQuestionsValue = new JLabel("-");

    private final JButton inspectBtn = UIUtil.withIcon(
            UIUtil.secondaryButton("Inspect Questions"), UIUtil.IconType.QUESTIONS, 14, UIUtil.TEXT);
    private final JButton approveBtn = UIUtil.withIcon(
            UIUtil.successButton("Approve Quiz"), UIUtil.IconType.CHECK, 14, Color.WHITE);
    private final JButton rejectBtn = UIUtil.withIcon(
            UIUtil.dangerButton("Reject Quiz"), UIUtil.IconType.CLOSE, 13, Color.WHITE);

    private List<Quiz> allQuizzes = new ArrayList<>();
    private List<Quiz> filteredQuizzes = new ArrayList<>();

    public QuizManagementPanel() {
        setLayout(new BorderLayout(0, UIUtil.SPACE_MD));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        add(buildHeaderSurface(), BorderLayout.NORTH);
        add(buildMasterDetailSplit(), BorderLayout.CENTER);
        add(buildActionBar(), BorderLayout.SOUTH);

        statusFilterCombo.addActionListener(e -> applyFilter());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateInspector();
            }
        });

        configureTable();
        refreshTable();
    }

    private JPanel buildHeaderSurface() {
        UIUtil.RoundedCardPanel surface = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        surface.setAccent(UIUtil.ADMIN_INDIGO, UIUtil.AccentPosition.LEFT);
        surface.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        countBadgeSlot.setOpaque(false);
        surface.add(UIUtil.numberedSectionHeader(
                "01",
                "Quiz Content Approval Queue",
                "Review quizzes submitted by faculty creators before publishing to participants",
                countBadgeSlot), BorderLayout.NORTH);

        JPanel toolbar = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        toolbar.setOpaque(false);

        JPanel leftFilter = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        leftFilter.setOpaque(false);
        JLabel filterLbl = UIUtil.fieldLabel("Filter Status:");
        UIUtil.styleCombo(statusFilterCombo);
        statusFilterCombo.setPreferredSize(new Dimension(210, UIUtil.INPUT_HEIGHT));
        leftFilter.add(filterLbl);
        leftFilter.add(statusFilterCombo);

        JButton refreshBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Refresh Queue"), UIUtil.IconType.REFRESH, 13, UIUtil.TEXT);
        refreshBtn.addActionListener(e -> refreshTable());

        toolbar.add(leftFilter, BorderLayout.WEST);
        toolbar.add(refreshBtn, BorderLayout.EAST);
        surface.add(toolbar, BorderLayout.SOUTH);
        return surface;
    }

    private JPanel buildMasterDetailSplit() {
        JPanel split = new JPanel(new GridBagLayout());
        split.setBackground(UIUtil.BACKGROUND);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1.0;

        gc.gridx = 0;
        gc.weightx = 0.58;
        gc.insets = new Insets(0, 0, 0, UIUtil.SPACE_MD);
        split.add(buildCatalogCard(), gc);

        gc.gridx = 1;
        gc.weightx = 0.42;
        gc.insets = new Insets(0, 0, 0, 0);
        split.add(buildInspectorCard(), gc);

        return split;
    }

    private JPanel buildCatalogCard() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setMinimumSize(new Dimension(0, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        card.add(UIUtil.sectionHeader("Submitted Quiz Registry", "Select a quiz to review specification and questions"), BorderLayout.NORTH);

        JScrollPane scroll = UIUtil.scroll(table);

        JPanel empty = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.APPROVAL, 30, UIUtil.TEXT_SUBTLE),
                "No Quizzes in Filter",
                "Try choosing 'ALL STATUSES' or waiting for creator submissions.");

        catalogContainer.setOpaque(false);
        catalogContainer.add(scroll, "table");
        catalogContainer.add(empty, "empty");
        catalogLayout.show(catalogContainer, "table");

        card.add(catalogContainer, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildInspectorCard() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setMinimumSize(new Dimension(0, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        card.add(UIUtil.numberedSectionHeader("02", "Quiz Briefing", "Metadata & readiness check", null), BorderLayout.NORTH);

        JPanel emptyState = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.QUIZ, 28, UIUtil.TEXT_MUTED),
                "No Quiz Selected",
                "Click a quiz row on the left to inspect its details.");

        JPanel detailContent = new UIUtil.ViewportWidthPanel();
        detailContent.setLayout(new GridBagLayout());
        detailContent.setBackground(UIUtil.SURFACE);

        GridBagConstraints dc = new GridBagConstraints();
        dc.gridx = 0;
        dc.weightx = 1.0;
        dc.fill = GridBagConstraints.HORIZONTAL;
        dc.anchor = GridBagConstraints.NORTHWEST;

        inspectorBadgeSlot.setOpaque(false);
        dc.gridy = 0;
        dc.insets = new Insets(0, 0, UIUtil.SPACE_SM, 0);
        detailContent.add(inspectorBadgeSlot, dc);

        dc.gridy = 1;
        dc.insets = new Insets(0, 0, UIUtil.SPACE_XS, 0);
        detailContent.add(inspectorTitleArea, dc);

        dc.gridy = 2;
        dc.insets = new Insets(0, 0, UIUtil.SPACE_MD, 0);
        detailContent.add(inspectorDescArea, dc);

        JPanel metaBox = new JPanel(new GridBagLayout());
        metaBox.setBackground(UIUtil.SURFACE_ELEVATED);
        metaBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(UIUtil.SPACE_SM, UIUtil.SPACE_MD, UIUtil.SPACE_SM, UIUtil.SPACE_MD)));
        addMetaRow(metaBox, 0, "FACULTY AUTHOR", inspectorAuthorValue, true);
        addMetaRow(metaBox, 1, "DURATION LIMIT", inspectorDurationValue, true);
        addMetaRow(metaBox, 2, "TOTAL MARKS", inspectorMarksValue, true);
        addMetaRow(metaBox, 3, "QUESTION COUNT", inspectorQuestionsValue, false);

        dc.gridy = 3;
        dc.insets = new Insets(0, 0, 0, 0);
        detailContent.add(metaBox, dc);

        JScrollPane detailScroll = UIUtil.verticalScroll(detailContent);
        detailScroll.getViewport().setBackground(UIUtil.SURFACE);

        inspectorContainer.setBackground(UIUtil.SURFACE);
        inspectorContainer.add(emptyState, "empty");
        inspectorContainer.add(detailScroll, "detail");
        inspectorLayout.show(inspectorContainer, "empty");

        card.add(inspectorContainer, BorderLayout.CENTER);
        return card;
    }

    private void addMetaRow(JPanel box, int row, String label, JLabel valueLbl, boolean divider) {
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.gridy = row;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.insets = new Insets(0, 0, divider ? 6 : 0, 0);

        JPanel rowPanel = new JPanel(new BorderLayout());
        rowPanel.setBackground(UIUtil.SURFACE_ELEVATED);
        rowPanel.setBorder(divider
                ? BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, UIUtil.BORDER),
                        BorderFactory.createEmptyBorder(0, 0, 4, 0))
                : BorderFactory.createEmptyBorder(0, 0, 0, 0));

        JLabel key = new JLabel(label);
        key.setFont(UIUtil.smallBoldFont());
        key.setForeground(UIUtil.TEXT_MUTED);

        valueLbl.setFont(UIUtil.labelFont());
        valueLbl.setForeground(UIUtil.TEXT);
        valueLbl.setHorizontalAlignment(SwingConstants.RIGHT);

        rowPanel.add(key, BorderLayout.WEST);
        rowPanel.add(valueLbl, BorderLayout.EAST);
        box.add(rowPanel, gc);
    }

    private static JTextArea createWrappedArea(boolean title) {
        JTextArea area = new JTextArea();
        area.setEditable(false);
        area.setFocusable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setBorder(null);
        area.setFont(title ? UIUtil.subTitleFont() : UIUtil.normalFont());
        area.setForeground(title ? UIUtil.TEXT : UIUtil.TEXT_MUTED);
        return area;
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
        inspectBtn.addActionListener(e -> viewDetails());
        approveBtn.addActionListener(e -> changeStatus(true));
        rejectBtn.addActionListener(e -> changeStatus(false));

        left.add(inspectBtn);
        left.add(approveBtn);
        left.add(rejectBtn);

        bar.add(left, BorderLayout.WEST);
        return bar;
    }

    private void configureTable() {
        table.setRowHeight(36);
        TableColumnModel cols = table.getColumnModel();
        cols.getColumn(0).setPreferredWidth(46);
        cols.getColumn(0).setMaxWidth(56);
        cols.getColumn(0).setCellRenderer(UIUtil.monoCellRenderer());

        cols.getColumn(1).setPreferredWidth(210);

        cols.getColumn(2).setPreferredWidth(72);
        cols.getColumn(2).setCellRenderer(UIUtil.centeredCellRenderer());

        cols.getColumn(3).setPreferredWidth(62);
        cols.getColumn(3).setCellRenderer(UIUtil.centeredCellRenderer());

        cols.getColumn(4).setPreferredWidth(134);
        cols.getColumn(4).setMinWidth(124);
        cols.getColumn(4).setCellRenderer(UIUtil.statusBadgeRenderer());
    }

    public void refreshTable() {
        try {
            allQuizzes = quizService.getAllQuizzes();
            applyFilter();
        } catch (DatabaseException e) {
            JOptionPane.showMessageDialog(this, "Could not load quizzes:\n" + e.getMessage(),
                    "Database error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void applyFilter() {
        String filter = (String) statusFilterCombo.getSelectedItem();
        filteredQuizzes = allQuizzes.stream()
                .filter(q -> filter == null || filter.equals("ALL STATUSES") || q.getStatus().name().equals(filter))
                .toList();

        tableModel.setRowCount(0);
        for (Quiz quiz : filteredQuizzes) {
            tableModel.addRow(new Object[]{
                    "#" + quiz.getId(),
                    quiz.getTitle(),
                    quiz.getDurationMinutes() + " min",
                    quiz.getTotalMarks() + " pts",
                    quiz.getStatus() == null ? "Draft" : quiz.getStatus().getLabel()
            });
        }

        countBadgeSlot.removeAll();
        countBadgeSlot.add(UIUtil.badge(filteredQuizzes.size() + " Quizzes", UIUtil.ACCENT_SOFT, UIUtil.PRIMARY));
        countBadgeSlot.revalidate();
        countBadgeSlot.repaint();

        catalogLayout.show(catalogContainer, filteredQuizzes.isEmpty() ? "empty" : "table");
        updateInspector();
    }

    private void updateInspector() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= filteredQuizzes.size()) {
            inspectorLayout.show(inspectorContainer, "empty");
            inspectBtn.setEnabled(false);
            approveBtn.setEnabled(false);
            rejectBtn.setEnabled(false);
            return;
        }
        Quiz quiz = filteredQuizzes.get(row);
        inspectorBadgeSlot.removeAll();
        inspectorBadgeSlot.add(UIUtil.statusBadge(quiz.getStatus().name()));
        inspectorBadgeSlot.revalidate();
        inspectorBadgeSlot.repaint();

        inspectorTitleArea.setText(quiz.getTitle());
        String desc = quiz.getDescription();
        inspectorDescArea.setText(desc == null || desc.isBlank() ? "No description provided." : desc);
        inspectorAuthorValue.setText(quiz.getCreatorName() == null ? "Faculty" : quiz.getCreatorName());
        inspectorDurationValue.setText(quiz.getDurationMinutes() + " minutes");
        inspectorMarksValue.setText(quiz.getTotalMarks() + " marks");

        int qCount = 0;
        try {
            qCount = quizService.countQuestionsByQuiz(quiz.getId());
        } catch (DatabaseException ignored) {
        }
        inspectorQuestionsValue.setText(qCount + (qCount == 1 ? " question" : " questions"));
        inspectorQuestionsValue.setForeground(qCount == 0 ? UIUtil.DANGER_TEXT : UIUtil.TEXT);

        inspectBtn.setEnabled(true);
        approveBtn.setEnabled(quiz.getStatus() != QuizStatus.APPROVED);
        rejectBtn.setEnabled(quiz.getStatus() != QuizStatus.REJECTED);

        inspectorLayout.show(inspectorContainer, "detail");
    }

    private Quiz selectedQuiz() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= filteredQuizzes.size()) {
            JOptionPane.showMessageDialog(this, "Select a quiz in the table first.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        return filteredQuizzes.get(row);
    }

    private void viewDetails() {
        Quiz quiz = selectedQuiz();
        if (quiz == null) {
            return;
        }
        try {
            Quiz full = quizService.getQuizWithQuestions(quiz.getId());
            JPanel listPanel = new UIUtil.ViewportWidthPanel();
            listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));
            listPanel.setBackground(UIUtil.BACKGROUND);

            if (full.getQuestions().isEmpty()) {
                listPanel.add(UIUtil.emptyState("No Questions Authored",
                        "This quiz currently has 0 questions and cannot be approved yet."));
            } else {
                int num = 1;
                for (Question q : full.getQuestions()) {
                    JPanel qCard = new JPanel(new BorderLayout(0, UIUtil.SPACE_SM));
                    qCard.setBackground(UIUtil.SURFACE);
                    qCard.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                            BorderFactory.createEmptyBorder(UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG)));

                    JPanel top = new JPanel(new BorderLayout());
                    top.setBackground(UIUtil.SURFACE);
                    JLabel qHeader = new JLabel("Question " + num++);
                    qHeader.setFont(UIUtil.headingFont());
                    qHeader.setForeground(UIUtil.PRIMARY);
                    top.add(qHeader, BorderLayout.WEST);
                    top.add(UIUtil.badge(q.getMarks() + " Marks", UIUtil.ACCENT_SOFT, UIUtil.ACCENT), BorderLayout.EAST);
                    qCard.add(top, BorderLayout.NORTH);

                    JPanel body = new JPanel();
                    body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
                    body.setBackground(UIUtil.SURFACE);

                    JTextArea qText = createWrappedArea(false);
                    qText.setText(q.getText());
                    qText.setForeground(UIUtil.TEXT);
                    qText.setAlignmentX(LEFT_ALIGNMENT);
                    body.add(qText);
                    body.add(Box.createVerticalStrut(UIUtil.SPACE_SM));

                    for (Option opt : q.getOptions()) {
                        JPanel optRow = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
                        optRow.setBackground(opt.isCorrect() ? UIUtil.SUCCESS_LIGHT : UIUtil.SURFACE_ELEVATED);
                        optRow.setBorder(BorderFactory.createCompoundBorder(
                                BorderFactory.createLineBorder(opt.isCorrect() ? UIUtil.SUCCESS : UIUtil.BORDER, 1),
                                BorderFactory.createEmptyBorder(5, 10, 5, 10)));
                        optRow.setAlignmentX(LEFT_ALIGNMENT);

                        JLabel letterLbl = new JLabel("(" + opt.getLetter() + ") " + opt.getOptionText());
                        letterLbl.setFont(opt.isCorrect() ? UIUtil.labelFont() : UIUtil.normalFont());
                        letterLbl.setForeground(opt.isCorrect() ? UIUtil.SUCCESS_TEXT : UIUtil.TEXT);
                        optRow.add(letterLbl, BorderLayout.CENTER);
                        if (opt.isCorrect()) {
                            optRow.add(UIUtil.badge("CORRECT", UIUtil.SUCCESS, Color.WHITE), BorderLayout.EAST);
                        }
                        body.add(optRow);
                        body.add(Box.createVerticalStrut(4));
                    }

                    if (q.getExplanation() != null && !q.getExplanation().isBlank()) {
                        JLabel expLbl = new JLabel("Explanation: " + q.getExplanation());
                        expLbl.setFont(UIUtil.smallFont());
                        expLbl.setForeground(UIUtil.TEXT_MUTED);
                        expLbl.setAlignmentX(LEFT_ALIGNMENT);
                        body.add(Box.createVerticalStrut(4));
                        body.add(expLbl);
                    }

                    qCard.add(body, BorderLayout.CENTER);
                    qCard.setAlignmentX(LEFT_ALIGNMENT);
                    listPanel.add(qCard);
                    listPanel.add(Box.createVerticalStrut(UIUtil.SPACE_SM));
                }
            }

            String subtitle = "Author: " + (full.getCreatorName() == null ? "Faculty" : full.getCreatorName())
                    + "  •  " + full.getDurationMinutes() + " min  •  " + full.getTotalMarks() + " marks";
            UIUtil.showInspectionDialog(this, "Inspect Quiz #" + full.getId() + ": " + full.getTitle(),
                    subtitle, UIUtil.PRIMARY, UIUtil.verticalScroll(listPanel));
        } catch (QuizNotFoundException | DatabaseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void changeStatus(boolean approve) {
        Quiz quiz = selectedQuiz();
        if (quiz == null) {
            return;
        }
        try {
            if (approve) {
                if (quiz.getStatus() == QuizStatus.APPROVED) {
                    JOptionPane.showMessageDialog(this, "Quiz is already approved.", "Notice", JOptionPane.INFORMATION_MESSAGE);
                    return;
                }
                quizService.approveQuiz(quiz.getId(), Role.ADMIN);
                JOptionPane.showMessageDialog(this,
                        "Quiz #" + quiz.getId() + " ('" + quiz.getTitle() + "') approved successfully.\nIt is now published and available to students.",
                        "Quiz Approved", JOptionPane.INFORMATION_MESSAGE);
            } else {
                int choice = JOptionPane.showConfirmDialog(this,
                        "Reject quiz '" + quiz.getTitle() + "'?\nThe creator will see it as REJECTED.",
                        "Confirm Rejection", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (choice != JOptionPane.YES_OPTION) {
                    return;
                }
                quizService.rejectQuiz(quiz.getId(), Role.ADMIN);
                JOptionPane.showMessageDialog(this, "Quiz rejected.", "Quiz Rejected", JOptionPane.INFORMATION_MESSAGE);
            }
            refreshTable();
        } catch (InvalidQuizException | DatabaseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Action Failed", JOptionPane.ERROR_MESSAGE);
        }
    }
}
