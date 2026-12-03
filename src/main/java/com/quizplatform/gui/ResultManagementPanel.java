package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.model.Feedback;
import com.quizplatform.model.Result;
import com.quizplatform.model.Role;
import com.quizplatform.model.User;
import com.quizplatform.service.ResultService;
import com.quizplatform.service.SystemSettingsService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumnModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Window;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Scholar Studio results and reports workspace, shared by Admin and Quiz Creator:
 *  - Admin: All assessment records across the platform
 *  - Quiz Creator: Participant attempts on creator-authored quizzes
 */
public class ResultManagementPanel extends JPanel {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final User currentUser;
    private final ResultService resultService = new ResultService();
    private double activePassThreshold = SystemSettingsService.DEFAULT_PASS_PERCENTAGE;

    private final JTextField searchField = new JTextField(20);
    private final JButton clearSearchButton = UIUtil.compactSecondaryButton("Clear");
    private final JPanel countBadgeSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));

    private final DefaultTableModel tableModel = UIUtil.emptyModel(
            "ID", "Participant", "Quiz Title", "Submitted", "Marks", "Score %", "Accuracy");
    private final JTable table = UIUtil.readOnlyTable(tableModel);
    private final CardLayout contentCardLayout = new CardLayout();
    private final JPanel contentContainer = new JPanel(contentCardLayout);

    private List<Result> results = new ArrayList<>();
    private List<Result> filteredResults = new ArrayList<>();

    public ResultManagementPanel(User currentUser) {
        this.currentUser = currentUser;
        setLayout(new BorderLayout(0, UIUtil.SPACE_MD));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        add(buildHeaderSurface(), BorderLayout.NORTH);
        add(buildTableWorkspace(), BorderLayout.CENTER);
        add(buildActionBar(), BorderLayout.SOUTH);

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

        configureTable();
        refreshTable();
    }

    private Color roleAccent() {
        return currentUser.getRole() == Role.ADMIN ? UIUtil.ADMIN_INDIGO : UIUtil.CREATOR_TEAL;
    }

    private JPanel buildHeaderSurface() {
        String title = currentUser.getRole() == Role.ADMIN
                ? "Platform Assessment Reports"
                : "Student Quiz Results";
        String subtitle = currentUser.getRole() == Role.ADMIN
                ? "Institution-wide participant assessment records, evaluation reports, and mentor feedback"
                : "Participant scores on your quizzes with detailed scorecards and direct feedback authoring";

        UIUtil.RoundedCardPanel surface = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        surface.setAccent(roleAccent(), UIUtil.AccentPosition.LEFT);
        surface.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        countBadgeSlot.setOpaque(false);
        surface.add(UIUtil.numberedSectionHeader("01", title, subtitle, countBadgeSlot), BorderLayout.NORTH);

        JPanel toolbar = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        toolbar.setBackground(UIUtil.SURFACE);

        JPanel searchLeft = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        searchLeft.setBackground(UIUtil.SURFACE);

        JLabel searchLbl = new JLabel("Search Results",
                UIUtil.vectorIcon(UIUtil.IconType.SEARCH, 14, UIUtil.TEXT_MUTED),
                SwingConstants.LEFT);
        searchLbl.setIconTextGap(6);
        searchLbl.setFont(UIUtil.labelFont());
        searchLbl.setForeground(UIUtil.TEXT_MUTED);

        UIUtil.styleField(searchField);
        searchField.setPreferredSize(new Dimension(220, UIUtil.INPUT_HEIGHT));
        searchField.setToolTipText("Filter by participant name or quiz title");

        searchLeft.add(searchLbl, BorderLayout.WEST);
        searchLeft.add(searchField, BorderLayout.CENTER);

        clearSearchButton.setEnabled(false);
        clearSearchButton.addActionListener(e -> {
            searchField.setText("");
            searchField.requestFocusInWindow();
        });

        JButton refreshBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Refresh"), UIUtil.IconType.REFRESH, 13, UIUtil.TEXT);
        refreshBtn.addActionListener(e -> refreshTable());

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, UIUtil.SPACE_SM, 0));
        rightBtns.setBackground(UIUtil.SURFACE);
        rightBtns.add(clearSearchButton);
        rightBtns.add(refreshBtn);

        toolbar.add(searchLeft, BorderLayout.CENTER);
        toolbar.add(rightBtns, BorderLayout.EAST);
        surface.add(toolbar, BorderLayout.SOUTH);

        return surface;
    }

    private JPanel buildTableWorkspace() {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(UIUtil.SURFACE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG)));

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(UIUtil.BORDER, 1));
        scroll.getViewport().setBackground(UIUtil.SURFACE);

        JPanel empty = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.REPORTS, 30, UIUtil.TEXT_MUTED),
                "No Assessment Records Found",
                "Submitted participant attempts matching your criteria will appear here.");

        contentContainer.setBackground(UIUtil.SURFACE);
        contentContainer.add(scroll, "table");
        contentContainer.add(empty, "empty");
        contentCardLayout.show(contentContainer, "table");

        card.add(contentContainer, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildActionBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(UIUtil.SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_SM, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG)));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        buttons.setBackground(UIUtil.SURFACE);

        JButton report = UIUtil.withIcon(
                UIUtil.primaryButton("View Assessment Report"), UIUtil.IconType.REPORTS, 14, Color.WHITE);
        JButton feedback = UIUtil.withIcon(
                UIUtil.successButton("Add Instructor Feedback"), UIUtil.IconType.FEEDBACK, 14, Color.WHITE);

        report.addActionListener(e -> viewReport());
        feedback.addActionListener(e -> giveFeedback());

        buttons.add(report);
        buttons.add(feedback);
        bar.add(buttons, BorderLayout.WEST);
        return bar;
    }

    private void configureTable() {
        table.setRowHeight(36);
        TableColumnModel cols = table.getColumnModel();
        cols.getColumn(0).setPreferredWidth(50);
        cols.getColumn(0).setMaxWidth(62);
        cols.getColumn(0).setCellRenderer(UIUtil.monoCellRenderer());

        cols.getColumn(1).setPreferredWidth(140);
        cols.getColumn(2).setPreferredWidth(175);
        cols.getColumn(3).setPreferredWidth(125);
        cols.getColumn(3).setCellRenderer(UIUtil.centeredCellRenderer());

        cols.getColumn(4).setPreferredWidth(76);
        cols.getColumn(4).setCellRenderer(UIUtil.centeredCellRenderer());

        cols.getColumn(5).setPreferredWidth(84);
        cols.getColumn(6).setPreferredWidth(76);
        cols.getColumn(6).setCellRenderer(UIUtil.centeredCellRenderer());
    }

    public void refreshTable() {
        try {
            activePassThreshold = resultService.getPassPercentage();
            table.getColumnModel().getColumn(5).setCellRenderer(
                    UIUtil.percentageBadgeRenderer(activePassThreshold));

            results = currentUser.getRole() == Role.ADMIN
                    ? resultService.getAllResults()
                    : resultService.getResultsForCreator(currentUser.getId());
            applyFilter();
        } catch (DatabaseException e) {
            JOptionPane.showMessageDialog(this, "Could not load results:\n" + e.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void applyFilter() {
        String filter = searchField.getText().trim().toLowerCase();
        clearSearchButton.setEnabled(!filter.isEmpty());

        filteredResults = results.stream()
                .filter(r -> filter.isEmpty()
                        || (r.getParticipantName() != null && r.getParticipantName().toLowerCase().contains(filter))
                        || (r.getQuizTitle() != null && r.getQuizTitle().toLowerCase().contains(filter)))
                .toList();

        tableModel.setRowCount(0);
        for (Result result : filteredResults) {
            tableModel.addRow(new Object[]{
                    "#" + result.getId(),
                    result.getParticipantName(),
                    result.getQuizTitle(),
                    result.getSubmittedAt() == null ? "-" : DATE_FORMAT.format(result.getSubmittedAt()),
                    result.getObtainedMarks() + " / " + result.getTotalMarks(),
                    String.format("%.1f%%", result.getPercentage()),
                    result.getCorrectAnswers() + " / " + result.getTotalQuestions()
            });
        }

        countBadgeSlot.removeAll();
        countBadgeSlot.add(UIUtil.badge(filteredResults.size() + " Records", UIUtil.ACCENT_SOFT, UIUtil.PRIMARY));
        countBadgeSlot.revalidate();
        countBadgeSlot.repaint();

        contentCardLayout.show(contentContainer, filteredResults.isEmpty() ? "empty" : "table");
    }

    private Result selectedResult() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= filteredResults.size()) {
            JOptionPane.showMessageDialog(this, "Select a participant result in the table first.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        return filteredResults.get(row);
    }

    private void viewReport() {
        Result result = selectedResult();
        if (result == null) {
            return;
        }
        JPanel body = new UIUtil.ViewportWidthPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(UIUtil.BACKGROUND);

        boolean passed = result.isPassed(activePassThreshold);
        JPanel scoreCard = new JPanel(new GridLayout(1, 4, UIUtil.SPACE_SM, 0));
        scoreCard.setBackground(UIUtil.BACKGROUND);
        scoreCard.add(miniMetric("SCORE", String.format("%.1f%%", result.getPercentage()), passed ? UIUtil.SUCCESS_TEXT : UIUtil.DANGER_TEXT));
        scoreCard.add(miniMetric("MARKS", result.getObtainedMarks() + " / " + result.getTotalMarks(), UIUtil.TEXT));
        scoreCard.add(miniMetric("CORRECT", result.getCorrectAnswers() + " / " + result.getTotalQuestions(), UIUtil.SUCCESS_TEXT));
        scoreCard.add(miniMetric("OUTCOME", passed ? "PASSED" : "FAILED", passed ? UIUtil.SUCCESS_TEXT : UIUtil.DANGER_TEXT));
        scoreCard.setAlignmentX(LEFT_ALIGNMENT);
        body.add(scoreCard);
        body.add(Box.createVerticalStrut(UIUtil.SPACE_MD));

        JPanel feedbackSection = new JPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        feedbackSection.setBackground(UIUtil.SURFACE);
        feedbackSection.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG)));
        feedbackSection.add(UIUtil.heading("Instructor Feedback Log"), BorderLayout.NORTH);

        JPanel fbList = new JPanel();
        fbList.setLayout(new BoxLayout(fbList, BoxLayout.Y_AXIS));
        fbList.setBackground(UIUtil.SURFACE);

        try {
            List<Feedback> feedbackList = resultService.getFeedbackForResult(result.getId());
            if (feedbackList.isEmpty()) {
                JLabel none = UIUtil.mutedLabel("No instructor feedback recorded yet for this attempt.");
                fbList.add(none);
            } else {
                for (Feedback fb : feedbackList) {
                    JPanel row = new JPanel(new BorderLayout(0, 4));
                    row.setBackground(UIUtil.SURFACE_ELEVATED);
                    row.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                            BorderFactory.createEmptyBorder(8, 12, 8, 12)));
                    row.setAlignmentX(LEFT_ALIGNMENT);

                    JLabel meta = new JLabel((fb.getCommentedByName() == null ? "Instructor" : fb.getCommentedByName())
                            + "  •  " + (fb.getCreatedAt() == null ? "-" : DATE_FORMAT.format(fb.getCreatedAt())));
                    meta.setFont(UIUtil.smallBoldFont());
                    meta.setForeground(UIUtil.TEXT_MUTED);

                    JTextArea comment = new JTextArea(fb.getComment());
                    comment.setFont(UIUtil.normalFont());
                    comment.setForeground(UIUtil.TEXT);
                    comment.setBackground(UIUtil.SURFACE_ELEVATED);
                    comment.setLineWrap(true);
                    comment.setWrapStyleWord(true);
                    comment.setEditable(false);
                    comment.setBorder(null);

                    row.add(meta, BorderLayout.NORTH);
                    row.add(comment, BorderLayout.CENTER);
                    fbList.add(row);
                    fbList.add(Box.createVerticalStrut(6));
                }
            }
        } catch (DatabaseException e) {
            fbList.add(UIUtil.mutedLabel("Feedback log unavailable: " + e.getMessage()));
        }

        feedbackSection.add(fbList, BorderLayout.CENTER);
        feedbackSection.setAlignmentX(LEFT_ALIGNMENT);
        body.add(feedbackSection);

        String subtitle = "Participant: " + result.getParticipantName()
                + "  •  Time Taken: " + result.getFormattedTimeTaken()
                + "  •  Pass mark: " + SystemSettingsService.formatPercentage(activePassThreshold) + "%";
        UIUtil.showInspectionDialog(this, "Assessment Report: " + result.getQuizTitle(),
                subtitle, roleAccent(), UIUtil.verticalScroll(body));
    }

    private JPanel miniMetric(String label, String value, Color valueColor) {
        JPanel p = new JPanel(new BorderLayout(0, 2));
        p.setBackground(UIUtil.SURFACE);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(10, 12, 10, 12)));

        JLabel cap = new JLabel(label);
        cap.setFont(UIUtil.smallBoldFont());
        cap.setForeground(UIUtil.TEXT_MUTED);

        JLabel val = new JLabel(value);
        val.setFont(UIUtil.subTitleFont());
        val.setForeground(valueColor);

        p.add(cap, BorderLayout.NORTH);
        p.add(val, BorderLayout.CENTER);
        return p;
    }

    private void giveFeedback() {
        Result result = selectedResult();
        if (result == null) {
            return;
        }
        String comment = showMultilineFeedbackDialog(result);
        if (comment == null || comment.trim().isEmpty()) {
            return;
        }
        try {
            resultService.addFeedback(result.getId(), result.getQuizId(),
                    result.getParticipantId(), currentUser.getId(), comment.trim());
            JOptionPane.showMessageDialog(this, "Feedback submitted successfully.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
        } catch (InvalidQuizException | DatabaseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Could Not Add Feedback",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private String showMultilineFeedbackDialog(Result result) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Add Instructor Feedback", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        root.setBackground(UIUtil.BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(UIUtil.SPACE_LG, UIUtil.SPACE_XL, UIUtil.SPACE_LG, UIUtil.SPACE_XL));

        root.add(UIUtil.sectionSurface(
                null,
                "Instructor Feedback",
                "Participant: " + result.getParticipantName() + "  •  Quiz: " + result.getQuizTitle(),
                roleAccent(),
                null), BorderLayout.NORTH);

        JTextArea commentArea = new JTextArea(5, 36);
        UIUtil.styleTextArea(commentArea);
        JScrollPane scroll = new JScrollPane(commentArea);
        scroll.setBorder(BorderFactory.createLineBorder(UIUtil.BORDER_STRONG, 1));

        JPanel center = new JPanel(new BorderLayout(0, UIUtil.SPACE_XS));
        center.setBackground(UIUtil.SURFACE);
        center.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG)));
        center.add(UIUtil.fieldLabel("Guidance & Review Message"), BorderLayout.NORTH);
        center.add(scroll, BorderLayout.CENTER);
        root.add(center, BorderLayout.CENTER);

        final String[] accepted = new String[1];
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, UIUtil.SPACE_SM, 0));
        footer.setBackground(UIUtil.BACKGROUND);

        JButton cancel = UIUtil.secondaryButton("Cancel");
        JButton submit = UIUtil.withIcon(UIUtil.successButton("Send Feedback"), UIUtil.IconType.CHECK, 14, Color.WHITE);
        cancel.addActionListener(e -> dialog.dispose());
        submit.addActionListener(e -> {
            String text = commentArea.getText().trim();
            if (text.isEmpty()) {
                JOptionPane.showMessageDialog(dialog, "Feedback comment cannot be blank.",
                        "Validation", JOptionPane.WARNING_MESSAGE);
                return;
            }
            accepted[0] = text;
            dialog.dispose();
        });

        footer.add(cancel);
        footer.add(submit);
        root.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setSize(560, 360);
        dialog.setMinimumSize(new Dimension(480, 320));
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
        return accepted[0];
    }
}
