package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.model.Feedback;
import com.quizplatform.model.QuizCreator;
import com.quizplatform.service.ResultService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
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
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Scholar Studio Quiz Creator screen: feedback comments written for participants.
 */
public class FeedbackPanel extends JPanel {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final QuizCreator creator;
    private final ResultService resultService = new ResultService();

    private final JPanel countBadgeSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    private final DefaultTableModel tableModel = UIUtil.emptyModel(
            "ID", "Date Authored", "Student", "Quiz Title", "Feedback");
    private final JTable table = UIUtil.readOnlyTable(tableModel);
    private final CardLayout tableCardLayout = new CardLayout();
    private final JPanel tableCardContainer = new JPanel(tableCardLayout);

    // ---- Feedback reader inspector ----
    private final CardLayout detailLayout = new CardLayout();
    private final JPanel detailContainer = new JPanel(detailLayout);
    private final JLabel detailStudentValue = new JLabel("-");
    private final JLabel detailQuizValue = new JLabel("-");
    private final JLabel detailDateValue = new JLabel("-");
    private final JTextArea detailCommentArea = new JTextArea();

    private List<Feedback> feedbackList = new ArrayList<>();

    public FeedbackPanel(QuizCreator creator) {
        this.creator = creator;
        setLayout(new BorderLayout(0, UIUtil.SPACE_MD));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        add(buildHeaderSurface(), BorderLayout.NORTH);
        add(buildSplitWorkspace(), BorderLayout.CENTER);
        add(buildActionBar(), BorderLayout.SOUTH);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateDetailReader();
            }
        });

        configureTable();
        refreshTable();
    }

    private JPanel buildHeaderSurface() {
        countBadgeSlot.setOpaque(false);
        return UIUtil.sectionSurface(
                "01",
                "Participant Feedback Log",
                "Review personalized evaluation comments authored for students",
                UIUtil.CREATOR_TEAL,
                countBadgeSlot);
    }

    private JPanel buildSplitWorkspace() {
        JPanel split = new JPanel(new GridBagLayout());
        split.setBackground(UIUtil.BACKGROUND);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1.0;

        gc.gridx = 0;
        gc.weightx = 0.60;
        gc.insets = new Insets(0, 0, 0, UIUtil.SPACE_MD);
        split.add(buildTableCard(), gc);

        gc.gridx = 1;
        gc.weightx = 0.40;
        gc.insets = new Insets(0, 0, 0, 0);
        split.add(buildReaderCard(), gc);

        return split;
    }

    private JPanel buildTableCard() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setMinimumSize(new Dimension(0, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        card.add(UIUtil.sectionHeader("Sent Comments", "Select any entry to read the full feedback note"), BorderLayout.NORTH);

        JScrollPane scroll = UIUtil.scroll(table);

        JPanel empty = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.FEEDBACK, 30, UIUtil.TEXT_SUBTLE),
                "No Feedback Authored Yet",
                "Open 'Student Results' to write feedback on participant assessments.");

        tableCardContainer.setOpaque(false);
        tableCardContainer.add(scroll, "table");
        tableCardContainer.add(empty, "empty");
        tableCardLayout.show(tableCardContainer, "empty");

        card.add(tableCardContainer, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildReaderCard() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setMinimumSize(new Dimension(0, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        card.add(UIUtil.numberedSectionHeader("02", "Message Reader", "Full instructor guidance note", null), BorderLayout.NORTH);

        JPanel empty = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.FEEDBACK, 26, UIUtil.TEXT_MUTED),
                "No Entry Selected",
                "Click a row to view full text.");

        JPanel reader = new UIUtil.ViewportWidthPanel();
        reader.setLayout(new GridBagLayout());
        reader.setBackground(UIUtil.SURFACE);

        detailCommentArea.setEditable(false);
        detailCommentArea.setFocusable(false);
        UIUtil.styleTextArea(detailCommentArea);
        detailCommentArea.setBackground(UIUtil.SURFACE_ELEVATED);
        detailCommentArea.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(UIUtil.SPACE_MD, UIUtil.SPACE_MD, UIUtil.SPACE_MD, UIUtil.SPACE_MD)));

        GridBagConstraints rc = new GridBagConstraints();
        rc.gridx = 0;
        rc.weightx = 1.0;
        rc.fill = GridBagConstraints.HORIZONTAL;
        rc.anchor = GridBagConstraints.NORTHWEST;

        rc.gridy = 0;
        rc.insets = new Insets(0, 0, 6, 0);
        reader.add(metaBlock("STUDENT PARTICIPANT", detailStudentValue), rc);
        rc.gridy = 1;
        reader.add(metaBlock("ASSESSMENT QUIZ", detailQuizValue), rc);
        rc.gridy = 2;
        rc.insets = new Insets(0, 0, UIUtil.SPACE_MD, 0);
        reader.add(metaBlock("AUTHORED ON", detailDateValue), rc);

        rc.gridy = 3;
        rc.insets = new Insets(0, 0, 4, 0);
        reader.add(UIUtil.fieldLabel("Comment"), rc);

        rc.gridy = 4;
        rc.insets = new Insets(0, 0, 0, 0);
        reader.add(detailCommentArea, rc);

        detailContainer.setBackground(UIUtil.SURFACE);
        detailContainer.add(empty, "empty");
        detailContainer.add(UIUtil.verticalScroll(reader), "detail");
        detailLayout.show(detailContainer, "empty");

        card.add(detailContainer, BorderLayout.CENTER);
        return card;
    }

    private JPanel metaBlock(String caption, JLabel value) {
        JPanel p = new JPanel(new BorderLayout(0, 2));
        p.setBackground(UIUtil.SURFACE);
        JLabel cap = new JLabel(caption);
        cap.setFont(UIUtil.smallBoldFont());
        cap.setForeground(UIUtil.TEXT_MUTED);
        value.setFont(UIUtil.labelFont());
        value.setForeground(UIUtil.TEXT);
        p.add(cap, BorderLayout.NORTH);
        p.add(value, BorderLayout.CENTER);
        return p;
    }

    private JPanel buildActionBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(UIUtil.SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_SM, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG)));

        JButton refresh = UIUtil.withIcon(
                UIUtil.secondaryButton("Refresh Log"), UIUtil.IconType.REFRESH, 14, UIUtil.TEXT);
        refresh.addActionListener(e -> refreshTable());

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        left.setBackground(UIUtil.SURFACE);
        left.add(refresh);
        bar.add(left, BorderLayout.WEST);
        return bar;
    }

    private void configureTable() {
        table.setRowHeight(36);
        TableColumnModel cols = table.getColumnModel();
        cols.getColumn(0).setPreferredWidth(48);
        cols.getColumn(0).setMaxWidth(60);
        cols.getColumn(0).setCellRenderer(UIUtil.monoCellRenderer());

        cols.getColumn(1).setPreferredWidth(120);
        cols.getColumn(1).setCellRenderer(UIUtil.centeredCellRenderer());
        cols.getColumn(2).setPreferredWidth(120);
        cols.getColumn(3).setPreferredWidth(140);
        cols.getColumn(4).setPreferredWidth(180);
    }

    private void updateDetailReader() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= feedbackList.size()) {
            detailLayout.show(detailContainer, "empty");
            return;
        }
        Feedback fb = feedbackList.get(row);
        detailStudentValue.setText(fb.getParticipantName());
        detailQuizValue.setText(fb.getQuizTitle());
        detailDateValue.setText(fb.getCreatedAt() == null ? "-" : DATE_FORMAT.format(fb.getCreatedAt()));
        detailCommentArea.setText(fb.getComment());
        detailCommentArea.setCaretPosition(0);
        detailLayout.show(detailContainer, "detail");
    }

    public void refreshTable() {
        try {
            feedbackList = resultService.getFeedbackByAuthor(creator.getId());
            tableModel.setRowCount(0);
            for (Feedback feedback : feedbackList) {
                tableModel.addRow(new Object[]{
                        "#" + feedback.getId(),
                        feedback.getCreatedAt() == null ? "-" : DATE_FORMAT.format(feedback.getCreatedAt()),
                        feedback.getParticipantName(),
                        feedback.getQuizTitle(),
                        feedback.getComment()
                });
            }
            countBadgeSlot.removeAll();
            int n = feedbackList.size();
            countBadgeSlot.add(UIUtil.badge(n + (n == 1 ? " Entry" : " Entries"),
                    UIUtil.CREATOR_TEAL_LIGHT, new Color(0x11, 0x5E, 0x59)));
            countBadgeSlot.revalidate();
            countBadgeSlot.repaint();

            tableCardLayout.show(tableCardContainer, feedbackList.isEmpty() ? "empty" : "table");
            detailLayout.show(detailContainer, "empty");
        } catch (DatabaseException e) {
            JOptionPane.showMessageDialog(this,
                    "Could not load feedback log:\n" + e.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
