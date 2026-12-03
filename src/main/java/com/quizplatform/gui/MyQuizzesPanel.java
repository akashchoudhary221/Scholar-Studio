package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.exception.QuizNotFoundException;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizCreator;
import com.quizplatform.model.QuizStatus;
import com.quizplatform.model.Role;
import com.quizplatform.service.QuizService;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumnModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.Window;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Scholar Studio quiz authoring & management screen for Quiz Creators.
 * Lists creator-owned quizzes, summary counts, selected-quiz briefing,
 * detail editing (via existing QuizService.updateQuiz), question navigation,
 * approval submission (for Draft/Rejected only), and deletion.
 */
public class MyQuizzesPanel extends JPanel {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final QuizCreatorDashboard dashboard;
    private final QuizService quizService = new QuizService();
    private final int creatorId;

    // ---- Summary KPI Labels ----
    private final JLabel statTotalValue = summaryNumberLabel();
    private final JLabel statEditableValue = summaryNumberLabel();
    private final JLabel statPendingValue = summaryNumberLabel();
    private final JLabel statApprovedValue = summaryNumberLabel();

    // ---- Catalog Table & Content States ----
    private final DefaultTableModel tableModel = UIUtil.emptyModel(
            "Quiz Title", "Questions", "Duration", "Status");
    private final JTable table = UIUtil.readOnlyTable(tableModel);
    private final CardLayout workspaceLayout = new CardLayout();
    private final JPanel workspaceContainer = new JPanel(workspaceLayout);

    // ---- Selected Quiz Briefing Panel ----
    private final CardLayout briefingLayout = new CardLayout();
    private final JPanel briefingContainer = new JPanel(briefingLayout);
    private final JPanel briefingBadgeSlot = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    private final JLabel briefingIdLabel = new JLabel("-");
    private final JTextArea briefingTitleArea = createWrappedArea(true);
    private final JTextArea briefingDescArea = createWrappedArea(false);
    private final JLabel briefingMarksValue = new JLabel("-");
    private final JLabel briefingDurationValue = new JLabel("-");
    private final JLabel briefingQuestionsValue = new JLabel("-");
    private final JLabel briefingCreatedValue = new JLabel("-");
    private final JLabel briefingPolicyNote = new JLabel(" ");

    // ---- Contextual Action Controls ----
    private final JButton submitButton = withVectorIcon(
            UIUtil.primaryButton("Submit for Approval"), UIUtil.IconType.CHECK, 15, Color.WHITE);
    private final JButton editButton = withVectorIcon(
            UIUtil.secondaryButton("Edit Details"), UIUtil.IconType.QUIZ, 14, UIUtil.TEXT);
    private final JButton manageButton = withVectorIcon(
            UIUtil.secondaryButton("Manage Questions"), UIUtil.IconType.QUESTIONS, 14, UIUtil.TEXT);
    private final JButton deleteButton = withVectorIcon(
            UIUtil.dangerButton("Delete Quiz"), UIUtil.IconType.CLOSE, 13, Color.WHITE);

    private List<Quiz> quizzes = new ArrayList<>();
    private final Map<Integer, Integer> questionCounts = new HashMap<>();

    public MyQuizzesPanel(QuizCreatorDashboard dashboard, QuizCreator creator) {
        this.dashboard = dashboard;
        this.creatorId = creator.getId();
        setLayout(new BorderLayout(0, UIUtil.SPACE_SM));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        add(buildTopHeaderAndSummary(), BorderLayout.NORTH);
        add(buildWorkspaceCenter(), BorderLayout.CENTER);
        add(buildActionBar(), BorderLayout.SOUTH);

        configureTable();
        wireActionHandlers();
        refreshTable();
    }

    private JPanel buildTopHeaderAndSummary() {
        JPanel topStack = new JPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        topStack.setOpaque(false);

        JPanel headerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, UIUtil.SPACE_SM, 0));
        headerActions.setOpaque(false);

        JButton createBtn = withVectorIcon(
                UIUtil.tealButton("Create Quiz"), UIUtil.IconType.CREATE, 14, Color.WHITE);
        createBtn.addActionListener(e -> {
            if (dashboard != null) {
                dashboard.showCard("create");
            }
        });

        JButton refreshBtn = withVectorIcon(
                UIUtil.secondaryButton("Refresh"), UIUtil.IconType.REFRESH, 14, UIUtil.TEXT);
        refreshBtn.addActionListener(e -> refreshTable());

        headerActions.add(createBtn);
        headerActions.add(refreshBtn);

        JPanel headerSurface = UIUtil.sectionSurface(
                "01",
                "My Authored Quizzes",
                "Review drafts, manage questions, and submit completed quizzes for approval",
                UIUtil.CREATOR_TEAL,
                headerActions);

        // 4-card KPI strip using KpiStatCard
        JPanel summaryRow = new JPanel(new GridLayout(1, 4, UIUtil.SPACE_MD, 0));
        summaryRow.setOpaque(false);
        summaryRow.add(UIUtil.metricCard("MY QUIZZES", statTotalValue, "Created by you", UIUtil.CREATOR_TEAL, UIUtil.IconType.QUIZ));
        summaryRow.add(UIUtil.metricCard("DRAFT / REJECTED", statEditableValue, "Editable quizzes", UIUtil.SECONDARY, UIUtil.IconType.CREATE));
        summaryRow.add(UIUtil.metricCard("PENDING REVIEW", statPendingValue, "Awaiting approval", UIUtil.WARNING, UIUtil.IconType.APPROVAL));
        summaryRow.add(UIUtil.metricCard("APPROVED LIVE", statApprovedValue, "Published to students", UIUtil.SUCCESS, UIUtil.IconType.CHECK));

        topStack.add(headerSurface, BorderLayout.NORTH);
        topStack.add(summaryRow, BorderLayout.CENTER);
        return topStack;
    }

    private JPanel buildWorkspaceCenter() {
        workspaceContainer.setBackground(UIUtil.BACKGROUND);

        // Empty state with direct action to create the creator's first quiz
        JPanel emptySurface = new JPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        emptySurface.setBackground(UIUtil.SURFACE);
        emptySurface.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_2XL, UIUtil.SPACE_2XL, UIUtil.SPACE_2XL, UIUtil.SPACE_2XL)));

        JPanel emptyInner = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.QUIZ, 30, UIUtil.TEXT_MUTED),
                "No authored quizzes yet",
                "Create your first quiz to author questions and submit it for administrator approval.");
        emptyInner.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_LG, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG));
        emptySurface.add(emptyInner, BorderLayout.CENTER);

        JPanel emptyCta = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        emptyCta.setBackground(UIUtil.SURFACE);
        JButton createFirstBtn = withVectorIcon(
                UIUtil.primaryButton("Create Your First Quiz"), UIUtil.IconType.CREATE, 15, Color.WHITE);
        createFirstBtn.addActionListener(e -> {
            if (dashboard != null) {
                dashboard.showCard("create");
            }
        });
        emptyCta.add(createFirstBtn);
        emptySurface.add(emptyCta, BorderLayout.SOUTH);

        // Populated catalog split (Left 60% table, Right 40% Quiz Summary)
        JPanel catalogSplit = new JPanel(new GridBagLayout());
        catalogSplit.setBackground(UIUtil.BACKGROUND);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1.0;

        gc.gridx = 0;
        gc.weightx = 0.60;
        gc.insets = new Insets(0, 0, 0, UIUtil.SPACE_MD);
        catalogSplit.add(buildTableCard(), gc);

        gc.gridx = 1;
        gc.weightx = 0.40;
        gc.insets = new Insets(0, 0, 0, 0);
        catalogSplit.add(buildBriefingSection(), gc);

        workspaceContainer.add(emptySurface, "empty");
        workspaceContainer.add(catalogSplit, "catalog");
        workspaceLayout.show(workspaceContainer, "empty");
        return workspaceContainer;
    }

    private JPanel buildTableCard() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setMinimumSize(new Dimension(0, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_SM, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG));

        card.add(UIUtil.numberedSectionHeader(
                "02",
                "Quiz Catalog",
                "Select a quiz to edit details, author questions, or submit for approval",
                null), BorderLayout.NORTH);

        JScrollPane scroll = UIUtil.scroll(table);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildBriefingSection() {
        UIUtil.RoundedCardPanel section = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        section.setCardBackground(UIUtil.SURFACE_ELEVATED);
        section.setMinimumSize(new Dimension(0, 0));
        section.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_SM, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG));

        section.add(UIUtil.numberedSectionHeader(
                "03",
                "Quiz Details",
                "Metadata & workflow state",
                null), BorderLayout.NORTH);

        JPanel noneSelected = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.QUIZ, 24, UIUtil.TEXT_MUTED),
                "No quiz selected",
                "Choose a row to inspect details & actions.");

        JPanel body = new ViewportWidthPanel();
        body.setLayout(new GridBagLayout());
        body.setBackground(UIUtil.SURFACE_ELEVATED);
        body.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, UIUtil.SPACE_XS));

        GridBagConstraints bc = new GridBagConstraints();
        bc.gridx = 0;
        bc.weightx = 1.0;
        bc.fill = GridBagConstraints.HORIZONTAL;
        bc.anchor = GridBagConstraints.NORTHWEST;

        JPanel badgeIdRow = new JPanel(new BorderLayout());
        badgeIdRow.setBackground(UIUtil.SURFACE_ELEVATED);
        briefingBadgeSlot.setOpaque(false);
        briefingIdLabel.setFont(UIUtil.monoFont());
        briefingIdLabel.setForeground(UIUtil.TEXT_MUTED);
        badgeIdRow.add(briefingBadgeSlot, BorderLayout.WEST);
        badgeIdRow.add(briefingIdLabel, BorderLayout.EAST);

        briefingTitleArea.setBackground(UIUtil.SURFACE_ELEVATED);
        briefingTitleArea.setForeground(UIUtil.TEXT);

        briefingDescArea.setBackground(UIUtil.SURFACE_ELEVATED);
        briefingDescArea.setForeground(UIUtil.TEXT_MUTED);

        briefingPolicyNote.setFont(UIUtil.smallBoldFont());
        briefingPolicyNote.setForeground(UIUtil.TEXT_MUTED);
        briefingPolicyNote.setMinimumSize(new Dimension(0, 18));

        bc.gridy = 0;
        bc.insets = new Insets(0, 0, 4, 0);
        body.add(badgeIdRow, bc);

        bc.gridy = 1;
        bc.insets = new Insets(0, 0, 2, 0);
        body.add(briefingTitleArea, bc);

        bc.gridy = 2;
        bc.insets = new Insets(0, 0, UIUtil.SPACE_SM, 0);
        body.add(briefingDescArea, bc);

        bc.gridy = 3;
        bc.insets = new Insets(0, 0, 2, 0);
        body.add(buildMetaRow("QUESTIONS", briefingQuestionsValue), bc);

        bc.gridy = 4;
        bc.insets = new Insets(0, 0, 2, 0);
        body.add(buildMetaRow("TOTAL MARKS", briefingMarksValue), bc);

        bc.gridy = 5;
        bc.insets = new Insets(0, 0, 2, 0);
        body.add(buildMetaRow("DURATION", briefingDurationValue), bc);

        bc.gridy = 6;
        bc.insets = new Insets(0, 0, UIUtil.SPACE_XS, 0);
        body.add(buildMetaRow("CREATED", briefingCreatedValue), bc);

        bc.gridy = 7;
        bc.insets = new Insets(4, 0, 0, 0);
        body.add(briefingPolicyNote, bc);

        JScrollPane scroll = new JScrollPane(
                body,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(UIUtil.SURFACE_ELEVATED);

        briefingContainer.setBackground(UIUtil.SURFACE_ELEVATED);
        briefingContainer.add(noneSelected, "none");
        briefingContainer.add(scroll, "selected");
        briefingLayout.show(briefingContainer, "none");

        section.add(briefingContainer, BorderLayout.CENTER);
        return section;
    }

    private JPanel buildMetaRow(String caption, JLabel valueLabel) {
        JPanel row = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        row.setBackground(UIUtil.SURFACE_ELEVATED);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UIUtil.BORDER),
                BorderFactory.createEmptyBorder(2, 0, 4, 0)));

        JLabel cap = new JLabel(caption);
        cap.setFont(new Font("Segoe UI", Font.BOLD, 10));
        cap.setForeground(UIUtil.TEXT_MUTED);

        valueLabel.setFont(UIUtil.labelFont());
        valueLabel.setForeground(UIUtil.TEXT);

        row.add(cap, BorderLayout.WEST);
        row.add(valueLabel, BorderLayout.EAST);
        return row;
    }

    private JPanel buildActionBar() {
        JPanel bar = new JPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        bar.setBackground(UIUtil.SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_SM, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG)));

        JPanel leftActions = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        leftActions.setBackground(UIUtil.SURFACE);
        leftActions.add(submitButton);
        leftActions.add(editButton);
        leftActions.add(manageButton);

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        rightActions.setBackground(UIUtil.SURFACE);
        rightActions.add(deleteButton);

        bar.add(leftActions, BorderLayout.WEST);
        bar.add(rightActions, BorderLayout.EAST);
        return bar;
    }

    private void configureTable() {
        table.setRowHeight(34);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                Component c = super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
                if (c instanceof JLabel lbl) {
                    lbl.setHorizontalAlignment(SwingConstants.CENTER);
                    lbl.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
                }
                if (!isSelected) {
                    c.setBackground(row % 2 == 0 ? UIUtil.SURFACE : UIUtil.ZEBRA_ROW);
                }
                return c;
            }
        };

        TableColumnModel cols = table.getColumnModel();
        cols.getColumn(0).setPreferredWidth(185);

        cols.getColumn(1).setMinWidth(60);
        cols.getColumn(1).setPreferredWidth(68);
        cols.getColumn(1).setCellRenderer(centerRenderer);

        cols.getColumn(2).setMinWidth(62);
        cols.getColumn(2).setPreferredWidth(70);
        cols.getColumn(2).setCellRenderer(centerRenderer);

        cols.getColumn(3).setMinWidth(128);
        cols.getColumn(3).setPreferredWidth(136);
        cols.getColumn(3).setCellRenderer(UIUtil.statusBadgeRenderer());

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateSelectedQuizState();
            }
        });
    }

    private void wireActionHandlers() {
        submitButton.addActionListener(e -> submitForApproval());
        editButton.addActionListener(e -> editSelectedQuiz());
        manageButton.addActionListener(e -> manageQuestions());
        deleteButton.addActionListener(e -> deleteQuiz());
    }

    private static JLabel summaryNumberLabel() {
        JLabel lbl = new JLabel("-", SwingConstants.LEFT);
        lbl.setFont(UIUtil.subTitleFont().deriveFont(22f));
        lbl.setForeground(UIUtil.TEXT);
        return lbl;
    }

    private static JTextArea createWrappedArea(boolean bold) {
        JTextArea area = new JTextArea();
        area.setFont(bold ? UIUtil.headingFont() : UIUtil.smallFont());
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setFocusable(false);
        area.setBorder(null);
        area.setMinimumSize(new Dimension(0, bold ? 20 : 28));
        return area;
    }

    private static JButton withVectorIcon(JButton button, UIUtil.IconType iconType, int size, Color iconColor) {
        return UIUtil.withIcon(button, iconType, size, iconColor);
    }

    public void refreshTable() {
        int previousSelectionId = -1;
        int prevRow = table.getSelectedRow();
        if (prevRow >= 0 && prevRow < quizzes.size()) {
            previousSelectionId = quizzes.get(prevRow).getId();
        }

        try {
            quizzes = quizService.getQuizzesByCreator(creatorId);
            questionCounts.clear();
            tableModel.setRowCount(0);

            int editableCount = 0;
            int pendingCount = 0;
            int approvedCount = 0;
            int restoreIndex = -1;

            for (int i = 0; i < quizzes.size(); i++) {
                Quiz quiz = quizzes.get(i);
                int qCount = 0;
                try {
                    qCount = quizService.countQuestionsByQuiz(quiz.getId());
                } catch (DatabaseException ignored) {
                }
                questionCounts.put(quiz.getId(), qCount);

                QuizStatus status = quiz.getStatus() != null ? quiz.getStatus() : QuizStatus.DRAFT;
                if (status == QuizStatus.DRAFT || status == QuizStatus.REJECTED) {
                    editableCount++;
                } else if (status == QuizStatus.PENDING_APPROVAL) {
                    pendingCount++;
                } else if (status == QuizStatus.APPROVED || status == QuizStatus.PUBLISHED) {
                    approvedCount++;
                }

                if (quiz.getId() == previousSelectionId) {
                    restoreIndex = i;
                }

                tableModel.addRow(new Object[]{
                        quiz.getTitle(),
                        qCount + " qns",
                        quiz.getDurationMinutes() + " min",
                        status.getLabel()
                });
            }

            statTotalValue.setText(String.valueOf(quizzes.size()));
            statEditableValue.setText(String.valueOf(editableCount));
            statPendingValue.setText(String.valueOf(pendingCount));
            statApprovedValue.setText(String.valueOf(approvedCount));

            workspaceLayout.show(workspaceContainer, quizzes.isEmpty() ? "empty" : "catalog");
            if (restoreIndex >= 0) {
                table.setRowSelectionInterval(restoreIndex, restoreIndex);
            }
            updateSelectedQuizState();
        } catch (DatabaseException e) {
            JOptionPane.showMessageDialog(this, "Could not load quizzes:\n" + e.getMessage(),
                    "Database error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateSelectedQuizState() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= quizzes.size()) {
            briefingLayout.show(briefingContainer, "none");
            submitButton.setEnabled(false);
            editButton.setEnabled(false);
            manageButton.setEnabled(false);
            deleteButton.setEnabled(false);
            return;
        }

        Quiz quiz = quizzes.get(row);
        QuizStatus status = quiz.getStatus() != null ? quiz.getStatus() : QuizStatus.DRAFT;
        int qCount = questionCounts.getOrDefault(quiz.getId(), 0);
        boolean isOwner = quiz.getCreatedBy() == creatorId;
        boolean canEditOrSubmit = isOwner && (status == QuizStatus.DRAFT || status == QuizStatus.REJECTED);

        briefingBadgeSlot.removeAll();
        briefingBadgeSlot.add(UIUtil.statusBadge(status.getLabel()));
        briefingBadgeSlot.revalidate();
        briefingBadgeSlot.repaint();

        briefingIdLabel.setText("Quiz #" + quiz.getId());
        briefingTitleArea.setText(quiz.getTitle() != null ? quiz.getTitle() : "Untitled Quiz");
        String desc = quiz.getDescription();
        briefingDescArea.setText((desc == null || desc.isBlank()) ? "No description provided." : desc);

        briefingQuestionsValue.setText(qCount + (qCount == 1 ? " question" : " questions"));
        briefingMarksValue.setText(quiz.getTotalMarks() + " pts");
        briefingDurationValue.setText(quiz.getDurationMinutes() + " min");
        briefingCreatedValue.setText(quiz.getCreatedAt() != null ? DATE_FORMAT.format(quiz.getCreatedAt()) : "-");

        if (!isOwner) {
            briefingPolicyNote.setText("Read-only: created by another user.");
            briefingPolicyNote.setForeground(UIUtil.DANGER_TEXT);
        } else if (status == QuizStatus.DRAFT || status == QuizStatus.REJECTED) {
            if (qCount == 0) {
                briefingPolicyNote.setText("Add >= 1 question before submitting.");
                briefingPolicyNote.setForeground(UIUtil.WARNING_TEXT);
            } else {
                briefingPolicyNote.setText(status == QuizStatus.REJECTED
                        ? "Rejected: revise details/questions and re-submit."
                        : "Draft ready: edit details or submit for approval.");
                briefingPolicyNote.setForeground(UIUtil.SUCCESS_TEXT);
            }
        } else if (status == QuizStatus.PENDING_APPROVAL) {
            briefingPolicyNote.setText("Awaiting administrator review (edits locked).");
            briefingPolicyNote.setForeground(UIUtil.WARNING_TEXT);
        } else {
            briefingPolicyNote.setText("Approved for participants (metadata locked).");
            briefingPolicyNote.setForeground(UIUtil.SUCCESS_TEXT);
        }

        submitButton.setEnabled(canEditOrSubmit);
        editButton.setEnabled(canEditOrSubmit);
        manageButton.setEnabled(isOwner);
        deleteButton.setEnabled(canEditOrSubmit);

        briefingLayout.show(briefingContainer, "selected");
    }

    private Quiz selectedQuiz() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= quizzes.size()) {
            JOptionPane.showMessageDialog(this, "Select a quiz first from the table.", "No Selection",
                    JOptionPane.WARNING_MESSAGE);
            return null;
        }
        return quizzes.get(row);
    }

    private void editSelectedQuiz() {
        Quiz quiz = selectedQuiz();
        if (quiz == null) {
            return;
        }
        if (quiz.getCreatedBy() != creatorId) {
            JOptionPane.showMessageDialog(this, "You can only edit quizzes you created.",
                    "Access Denied", JOptionPane.WARNING_MESSAGE);
            return;
        }
        QuizStatus status = quiz.getStatus() != null ? quiz.getStatus() : QuizStatus.DRAFT;
        if (status != QuizStatus.DRAFT && status != QuizStatus.REJECTED) {
            JOptionPane.showMessageDialog(this,
                    "Only Draft or Rejected quizzes can have their metadata edited.",
                    "Edit Not Allowed", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Edit Quiz Details - #" + quiz.getId(), Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        root.setBackground(UIUtil.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_LG, UIUtil.SPACE_XL, UIUtil.SPACE_LG, UIUtil.SPACE_XL));

        root.add(UIUtil.numberedSectionHeader(
                "01",
                "Edit Quiz Metadata",
                "Status: " + status.getLabel() + "  •  Total Marks (" + quiz.getTotalMarks() + " pts) updates via Questions",
                UIUtil.statusBadge(status.getLabel())), BorderLayout.NORTH);

        JPanel formSurface = new JPanel(new GridBagLayout());
        formSurface.setBackground(UIUtil.SURFACE);
        formSurface.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_LG, UIUtil.SPACE_XL, UIUtil.SPACE_LG, UIUtil.SPACE_XL)));

        JTextField titleField = new JTextField(quiz.getTitle() != null ? quiz.getTitle() : "", 28);
        UIUtil.styleField(titleField);

        JTextArea descArea = new JTextArea(quiz.getDescription() != null ? quiz.getDescription() : "", 4, 28);
        descArea.setFont(UIUtil.normalFont());
        descArea.setForeground(UIUtil.TEXT);
        descArea.setLineWrap(true);
        descArea.setWrapStyleWord(true);
        JScrollPane descScroll = UIUtil.scroll(descArea);
        descScroll.setPreferredSize(new Dimension(320, 88));

        JTextField durationField = new JTextField(String.valueOf(quiz.getDurationMinutes()), 10);
        UIUtil.styleField(durationField);

        JLabel errorLabel = new JLabel(" ");
        errorLabel.setFont(UIUtil.smallBoldFont());
        errorLabel.setForeground(UIUtil.DANGER);

        GridBagConstraints fc = new GridBagConstraints();
        fc.gridx = 0;
        fc.weightx = 1.0;
        fc.fill = GridBagConstraints.HORIZONTAL;
        fc.anchor = GridBagConstraints.WEST;

        fc.gridy = 0;
        fc.insets = new Insets(0, 0, 2, 0);
        formSurface.add(UIUtil.fieldLabel("Quiz Title (minimum 3 characters)"), fc);

        fc.gridy = 1;
        fc.insets = new Insets(0, 0, UIUtil.SPACE_MD, 0);
        formSurface.add(titleField, fc);

        fc.gridy = 2;
        fc.insets = new Insets(0, 0, 2, 0);
        formSurface.add(UIUtil.fieldLabel("Description"), fc);

        fc.gridy = 3;
        fc.insets = new Insets(0, 0, UIUtil.SPACE_MD, 0);
        formSurface.add(descScroll, fc);

        fc.gridy = 4;
        fc.insets = new Insets(0, 0, 2, 0);
        formSurface.add(UIUtil.fieldLabel("Duration in Minutes (1 - 480)"), fc);

        fc.gridy = 5;
        fc.insets = new Insets(0, 0, UIUtil.SPACE_SM, 0);
        formSurface.add(durationField, fc);

        fc.gridy = 6;
        fc.insets = new Insets(2, 0, 0, 0);
        formSurface.add(errorLabel, fc);

        root.add(formSurface, BorderLayout.CENTER);

        JPanel btnBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, UIUtil.SPACE_SM, 0));
        btnBar.setBackground(UIUtil.BACKGROUND);

        JButton saveBtn = withVectorIcon(
                UIUtil.successButton("Save Changes"), UIUtil.IconType.CHECK, 15, Color.WHITE);
        JButton cancelBtn = UIUtil.secondaryButton("Cancel");

        cancelBtn.addActionListener(e -> dialog.dispose());
        saveBtn.addActionListener(e -> {
            errorLabel.setText(" ");
            String newTitle = titleField.getText().trim();
            String newDesc = descArea.getText().trim();
            int newDuration;
            try {
                newDuration = Integer.parseInt(durationField.getText().trim());
            } catch (NumberFormatException nfe) {
                errorLabel.setText("Duration must be a whole number of minutes (1 - 480).");
                return;
            }

            Quiz updated = new Quiz();
            updated.setId(quiz.getId());
            updated.setTitle(newTitle);
            updated.setDescription(newDesc);
            updated.setDurationMinutes(newDuration);
            updated.setTotalMarks(quiz.getTotalMarks());
            updated.setStatus(status);
            updated.setCreatedBy(quiz.getCreatedBy());
            updated.setCreatorName(quiz.getCreatorName());
            updated.setCreatedAt(quiz.getCreatedAt());

            try {
                quizService.updateQuiz(updated, creatorId, Role.QUIZ_CREATOR);
                dialog.dispose();
                refreshTable();
                if (dashboard != null) {
                    dashboard.refreshQuizSelector();
                }
                JOptionPane.showMessageDialog(MyQuizzesPanel.this,
                        "Quiz details updated successfully.",
                        "Quiz Updated", JOptionPane.INFORMATION_MESSAGE);
            } catch (InvalidQuizException | QuizNotFoundException | DatabaseException ex) {
                errorLabel.setText(ex.getMessage());
                JOptionPane.showMessageDialog(dialog, ex.getMessage(),
                        "Update Failed", JOptionPane.ERROR_MESSAGE);
            }
        });

        btnBar.add(cancelBtn);
        btnBar.add(saveBtn);
        root.add(btnBar, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(460, 420));
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    private void submitForApproval() {
        Quiz quiz = selectedQuiz();
        if (quiz == null) {
            return;
        }
        if (quiz.getCreatedBy() != creatorId) {
            JOptionPane.showMessageDialog(this, "You can only submit your own quizzes.",
                    "Access Denied", JOptionPane.WARNING_MESSAGE);
            return;
        }
        QuizStatus status = quiz.getStatus() != null ? quiz.getStatus() : QuizStatus.DRAFT;
        if (status != QuizStatus.DRAFT && status != QuizStatus.REJECTED) {
            JOptionPane.showMessageDialog(this,
                    "Only Draft or Rejected quizzes can be submitted for approval.",
                    "Submission Not Allowed", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            quizService.submitForApproval(quiz.getId(), creatorId, Role.QUIZ_CREATOR);
            JOptionPane.showMessageDialog(this,
                    "Quiz '" + quiz.getTitle() + "' submitted to the Administrator for approval.\n"
                            + "Once approved, students can take this quiz.", "Submitted Successfully",
                    JOptionPane.INFORMATION_MESSAGE);
            refreshTable();
            if (dashboard != null) {
                dashboard.refreshQuizSelector();
            }
        } catch (InvalidQuizException | QuizNotFoundException | DatabaseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Submission Failed",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void manageQuestions() {
        Quiz quiz = selectedQuiz();
        if (quiz != null && quiz.getCreatedBy() == creatorId && dashboard != null) {
            dashboard.openQuestionsFor(quiz.getId());
        }
    }

    private void deleteQuiz() {
        Quiz quiz = selectedQuiz();
        if (quiz == null) {
            return;
        }
        if (quiz.getCreatedBy() != creatorId) {
            JOptionPane.showMessageDialog(this, "You can only delete your own quizzes.",
                    "Access Denied", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!UIUtil.confirm(this, "Delete quiz '" + quiz.getTitle() + "' and all its questions?\nThis action cannot be undone.")) {
            return;
        }
        try {
            quizService.deleteQuiz(quiz.getId(), creatorId, Role.QUIZ_CREATOR);
            JOptionPane.showMessageDialog(this, "Quiz deleted.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            refreshTable();
            if (dashboard != null) {
                dashboard.refreshQuizSelector();
            }
        } catch (InvalidQuizException | QuizNotFoundException | DatabaseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Delete failed",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Tracks JScrollPane viewport width so briefing text wraps cleanly without horizontal scrollbars. */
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
