package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.model.Participant;
import com.quizplatform.model.Result;
import com.quizplatform.service.ResultService;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumnModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Scholar Studio participant attempt history panel ("My Attempt History").
 * Displays chronological submission records with PASS/FAIL semantic badges,
 * accuracy ratios, empty-state guidance, and detailed report navigation.
 */
public class PerformanceHistoryPanel extends JPanel {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private final ParticipantDashboard dashboard;
    private final int participantId;
    private final ResultService resultService = new ResultService();

    private final JPanel countBadgeSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    private final DefaultTableModel tableModel = UIUtil.emptyModel(
            "#", "Quiz Title", "Submission Date", "Marks", "Score", "Outcome", "Accuracy", "Time");
    private final JTable table = UIUtil.readOnlyTable(tableModel);

    private final CardLayout contentCardLayout = new CardLayout();
    private final JPanel contentContainer = new JPanel(contentCardLayout);
    private final JLabel selectionHintLabel = new JLabel("Select an attempt above to open its detailed report");

    private List<Result> results = new ArrayList<>();

    public PerformanceHistoryPanel(ParticipantDashboard dashboard, Participant participant) {
        this.dashboard = dashboard;
        this.participantId = participant.getId();
        setLayout(new BorderLayout(0, UIUtil.SPACE_MD));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_LG, UIUtil.SPACE_XL, UIUtil.SPACE_LG, UIUtil.SPACE_XL));

        add(buildHeaderSurface(), BorderLayout.NORTH);
        add(buildHistoryContent(), BorderLayout.CENTER);
        add(buildActionBar(), BorderLayout.SOUTH);

        configureTable();
        refreshTable();
    }

    private JPanel buildHeaderSurface() {
        countBadgeSlot.setOpaque(false);
        updateCountBadge(0);

        return UIUtil.sectionSurface(
                "01",
                "My Attempt History",
                "Chronological log of submitted quizzes with instant access to full answer reviews",
                UIUtil.ACCENT,
                countBadgeSlot);
    }

    private JPanel buildHistoryContent() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        JScrollPane scrollPane = UIUtil.scroll(table);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());

        // Helpful empty state using verified DashboardFrame route when supported
        JPanel emptyWrap = new JPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        emptyWrap.setBackground(UIUtil.SURFACE);
        emptyWrap.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_2XL, UIUtil.SPACE_2XL, UIUtil.SPACE_2XL, UIUtil.SPACE_2XL));

        JPanel emptyInner = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.HISTORY, 30, UIUtil.TEXT_MUTED),
                "No completed attempts yet",
                "Submitted quizzes appear here with marks, accuracy, and review links.");
        emptyInner.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_LG, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG));
        emptyWrap.add(emptyInner, BorderLayout.CENTER);

        if (dashboard != null) {
            JPanel emptyActions = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
            emptyActions.setBackground(UIUtil.SURFACE);
            JButton exploreBtn = withVectorIcon(
                    UIUtil.primaryButton("Explore Available Quizzes"), UIUtil.IconType.QUIZ, 15, Color.WHITE);
            exploreBtn.addActionListener(e -> dashboard.showCard("quizzes"));
            emptyActions.add(exploreBtn);
            emptyWrap.add(emptyActions, BorderLayout.SOUTH);
        }

        contentContainer.setBackground(UIUtil.SURFACE);
        contentContainer.add(scrollPane, "table");
        contentContainer.add(emptyWrap, "empty");
        contentCardLayout.show(contentContainer, "empty");

        card.add(contentContainer, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildActionBar() {
        JPanel bar = new JPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        bar.setBackground(UIUtil.SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_SM, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG)));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        buttons.setBackground(UIUtil.SURFACE);

        JButton detail = withVectorIcon(
                UIUtil.primaryButton("View Full Report & Review"), UIUtil.IconType.REPORTS, 15, Color.WHITE);
        JButton refresh = withVectorIcon(
                UIUtil.secondaryButton("Refresh History"), UIUtil.IconType.REFRESH, 14, UIUtil.TEXT);

        detail.addActionListener(e -> viewDetail());
        refresh.addActionListener(e -> refreshTable());

        buttons.add(detail);
        buttons.add(refresh);

        selectionHintLabel.setFont(UIUtil.smallFont());
        selectionHintLabel.setForeground(UIUtil.TEXT_MUTED);
        selectionHintLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        selectionHintLabel.setMinimumSize(new Dimension(0, 20));

        bar.add(buttons, BorderLayout.WEST);
        bar.add(selectionHintLabel, BorderLayout.CENTER);
        return bar;
    }

    private void configureTable() {
        table.setRowHeight(36);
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
        cols.getColumn(0).setMinWidth(40);
        cols.getColumn(0).setMaxWidth(54);
        cols.getColumn(0).setPreferredWidth(46);
        cols.getColumn(0).setCellRenderer(centerRenderer);

        cols.getColumn(1).setPreferredWidth(142);

        cols.getColumn(2).setMinWidth(124);
        cols.getColumn(2).setPreferredWidth(132);
        cols.getColumn(2).setCellRenderer(centerRenderer);

        cols.getColumn(3).setMinWidth(58);
        cols.getColumn(3).setPreferredWidth(64);
        cols.getColumn(3).setCellRenderer(centerRenderer);

        cols.getColumn(4).setMinWidth(72);
        cols.getColumn(4).setPreferredWidth(78);
        cols.getColumn(4).setCellRenderer(UIUtil.percentageBadgeRenderer(60.0));

        cols.getColumn(5).setMinWidth(74);
        cols.getColumn(5).setPreferredWidth(82);
        cols.getColumn(5).setCellRenderer(UIUtil.statusBadgeRenderer());

        cols.getColumn(6).setMinWidth(76);
        cols.getColumn(6).setPreferredWidth(84);
        cols.getColumn(6).setCellRenderer(centerRenderer);

        cols.getColumn(7).setMinWidth(54);
        cols.getColumn(7).setPreferredWidth(60);
        cols.getColumn(7).setCellRenderer(centerRenderer);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateSelectionHint();
            }
        });

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    viewDetail();
                }
            }
        });
    }

    private void updateCountBadge(int count) {
        countBadgeSlot.removeAll();
        String label = count + (count == 1 ? " Attempt" : " Attempts");
        countBadgeSlot.add(UIUtil.badge(
                label,
                count == 0 ? UIUtil.SURFACE_ELEVATED : UIUtil.ACCENT_SOFT,
                count == 0 ? UIUtil.TEXT_MUTED : UIUtil.PRIMARY));
        countBadgeSlot.revalidate();
        countBadgeSlot.repaint();
    }

    private void updateSelectionHint() {
        int row = table.getSelectedRow();
        if (row >= 0 && row < results.size()) {
            Result selected = results.get(row);
            selectionHintLabel.setText("Selected: #" + selected.getId() + " • " + selected.getQuizTitle());
        } else if (results.isEmpty()) {
            selectionHintLabel.setText("No evaluation records available");
        } else {
            selectionHintLabel.setText("Select an attempt above to open its detailed report");
        }
    }

    private static JButton withVectorIcon(JButton button, UIUtil.IconType iconType, int size, Color iconColor) {
        Icon icon = UIUtil.vectorIcon(iconType, size, iconColor);
        button.setIcon(icon);
        button.setIconTextGap(8);
        Dimension pref = button.getPreferredSize();
        Dimension adjusted = new Dimension(pref.width + size + 4, pref.height);
        button.setPreferredSize(adjusted);
        button.setMinimumSize(adjusted);
        return button;
    }

    public void refreshTable() {
        try {
            results = resultService.getHistory(participantId);
            table.getColumnModel().getColumn(4).setCellRenderer(
                    UIUtil.percentageBadgeRenderer(resultService.getPassPercentage()));
            tableModel.setRowCount(0);
            for (Result result : results) {
                String outcome = result.isPassed() ? "PASS" : "FAIL";
                tableModel.addRow(new Object[]{
                        "#" + result.getId(),
                        result.getQuizTitle(),
                        result.getSubmittedAt() == null ? "-" : DATE_FORMAT.format(result.getSubmittedAt()),
                        result.getObtainedMarks() + " / " + result.getTotalMarks(),
                        String.format("%.1f%%", result.getPercentage()),
                        outcome,
                        result.getCorrectAnswers() + " / " + result.getTotalQuestions() + " Correct",
                        result.getFormattedTimeTaken()
                });
            }
            updateCountBadge(results.size());
            contentCardLayout.show(contentContainer, results.isEmpty() ? "empty" : "table");
            updateSelectionHint();
        } catch (DatabaseException e) {
            JOptionPane.showMessageDialog(this, "Could not load history:\n" + e.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void viewDetail() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= results.size()) {
            JOptionPane.showMessageDialog(this, "Please select an attempt from the table to inspect.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        dashboard.openHistoryDetail(results.get(row));
    }
}
