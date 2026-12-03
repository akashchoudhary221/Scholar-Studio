package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidQuizException;
import com.quizplatform.model.Quiz;
import com.quizplatform.model.QuizCreator;
import com.quizplatform.service.QuizService;
import com.quizplatform.service.SystemSettingsService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * Scholar Studio Quiz Creator form: title, description and duration.
 * Newly created quizzes begin as DRAFT for question authoring before approval submission.
 */
public class CreateQuizPanel extends JPanel {

    private final QuizCreatorDashboard dashboard;
    private final QuizCreator creator;
    private final QuizService quizService = new QuizService();
    private final SystemSettingsService settingsService = new SystemSettingsService();
    private int lastAppliedDefaultDuration = SystemSettingsService.DEFAULT_DURATION_MINUTES;

    private final JTextField titleField = new JTextField(26);
    private final JTextArea descriptionArea = new JTextArea(4, 26);
    private final JTextField durationField = new JTextField(8);

    public CreateQuizPanel(QuizCreatorDashboard dashboard, QuizCreator creator) {
        this.dashboard = dashboard;
        this.creator = creator;
        setLayout(new BorderLayout(0, UIUtil.SPACE_MD));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        add(UIUtil.sectionSurface(
                "01",
                "Create New Quiz",
                "Define title, topic description, and duration. Quizzes begin in Draft mode for question authoring.",
                UIUtil.CREATOR_TEAL,
                null), BorderLayout.NORTH);

        add(buildWorkspaceSplit(), BorderLayout.CENTER);
        add(buildActionBar(), BorderLayout.SOUTH);

        lastAppliedDefaultDuration = settingsService.getDefaultDurationMinutesOrDefault();
        durationField.setText(String.valueOf(lastAppliedDefaultDuration));
    }

    /** Refreshes the duration default only if the creator has not customized the current input. */
    public void refreshDefaultDurationIfClean() {
        String current = durationField.getText().trim();
        if (current.isEmpty() || current.equals(String.valueOf(lastAppliedDefaultDuration))) {
            lastAppliedDefaultDuration = settingsService.getDefaultDurationMinutesOrDefault();
            durationField.setText(String.valueOf(lastAppliedDefaultDuration));
        }
    }

    private JPanel buildWorkspaceSplit() {
        JPanel split = new JPanel(new GridBagLayout());
        split.setBackground(UIUtil.BACKGROUND);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1.0;

        gc.gridx = 0;
        gc.weightx = 0.62;
        gc.insets = new Insets(0, 0, 0, UIUtil.SPACE_MD);
        split.add(buildFormCard(), gc);

        gc.gridx = 1;
        gc.weightx = 0.38;
        gc.insets = new Insets(0, 0, 0, 0);
        split.add(buildWorkflowGuideCard(), gc);

        return split;
    }

    private JPanel buildFormCard() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        card.setMinimumSize(new Dimension(0, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_LG, UIUtil.SPACE_XL, UIUtil.SPACE_LG, UIUtil.SPACE_XL));

        card.add(UIUtil.sectionHeader("Quiz Metadata", "All fields are required to create a draft quiz"), BorderLayout.NORTH);

        JPanel form = new UIUtil.ViewportWidthPanel();
        form.setLayout(new GridBagLayout());
        form.setBackground(UIUtil.SURFACE);

        UIUtil.styleField(titleField);
        UIUtil.styleField(durationField);
        UIUtil.styleTextArea(descriptionArea);

        JScrollPane descScroll = new JScrollPane(descriptionArea);
        descScroll.setBorder(BorderFactory.createLineBorder(UIUtil.BORDER_STRONG, 1));
        descScroll.setPreferredSize(new Dimension(260, 82));
        descScroll.setMinimumSize(new Dimension(120, 76));

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.NORTHWEST;

        gc.gridy = 0;
        gc.insets = new Insets(0, 0, 3, 0);
        form.add(UIUtil.fieldLabel("Quiz Title"), gc);
        gc.gridy = 1;
        gc.insets = new Insets(0, 0, 8, 0);
        form.add(titleField, gc);

        gc.gridy = 2;
        gc.insets = new Insets(0, 0, 3, 0);
        form.add(UIUtil.fieldLabel("Description & Scope"), gc);
        gc.gridy = 3;
        gc.insets = new Insets(0, 0, 8, 0);
        form.add(descScroll, gc);

        gc.gridy = 4;
        gc.insets = new Insets(0, 0, 3, 0);
        form.add(UIUtil.fieldLabel("Duration (Minutes, 1 - 480)"), gc);
        gc.gridy = 5;
        gc.insets = new Insets(0, 0, 4, 0);
        gc.fill = GridBagConstraints.NONE;
        durationField.setPreferredSize(new Dimension(140, UIUtil.INPUT_HEIGHT));
        form.add(durationField, gc);

        JPanel northWrap = new UIUtil.ViewportWidthPanel();
        northWrap.setLayout(new BorderLayout());
        northWrap.setBackground(UIUtil.SURFACE);
        northWrap.add(form, BorderLayout.NORTH);

        JScrollPane formScroll = UIUtil.verticalScroll(northWrap);
        formScroll.getViewport().setBackground(UIUtil.SURFACE);
        card.add(formScroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildWorkflowGuideCard() {
        JPanel card = new JPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setBackground(UIUtil.SURFACE_ELEVATED);
        card.setMinimumSize(new Dimension(0, 0));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG)));

        card.add(UIUtil.numberedSectionHeader("02", "Authoring Lifecycle", "How a quiz moves to publication", null), BorderLayout.NORTH);

        JPanel steps = new UIUtil.ViewportWidthPanel();
        steps.setLayout(new GridBagLayout());
        steps.setBackground(UIUtil.SURFACE_ELEVATED);
        GridBagConstraints sc = new GridBagConstraints();
        sc.gridx = 0;
        sc.weightx = 1.0;
        sc.fill = GridBagConstraints.HORIZONTAL;
        sc.anchor = GridBagConstraints.NORTHWEST;

        sc.gridy = 0;
        sc.insets = new Insets(0, 0, UIUtil.SPACE_XS, 0);
        steps.add(buildStepRow("1. Draft Header", "Creates the quiz shell in Draft status with total marks initialized to 0."), sc);
        sc.gridy = 1;
        sc.insets = new Insets(0, 0, UIUtil.SPACE_XS, 0);
        steps.add(buildStepRow("2. Question Bank", "You will jump straight to adding A-D multiple-choice questions and explanations."), sc);
        sc.gridy = 2;
        sc.insets = new Insets(0, 0, 0, 0);
        steps.add(buildStepRow("3. Admin Approval", "Submit from My Quizzes once ready. Approved quizzes lock against edits while live."), sc);

        JScrollPane stepsScroll = UIUtil.verticalScroll(steps);
        stepsScroll.getViewport().setBackground(UIUtil.SURFACE_ELEVATED);
        card.add(stepsScroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildStepRow(String heading, String detail) {
        JPanel row = new JPanel(new BorderLayout(0, 2));
        row.setBackground(UIUtil.SURFACE);
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(UIUtil.SPACE_SM, UIUtil.SPACE_MD, UIUtil.SPACE_SM, UIUtil.SPACE_MD)));

        JLabel title = new JLabel(heading);
        title.setFont(UIUtil.labelFont());
        title.setForeground(UIUtil.CREATOR_TEAL);

        JTextArea copy = new JTextArea(detail);
        copy.setFont(UIUtil.smallFont());
        copy.setForeground(UIUtil.TEXT_MUTED);
        copy.setBackground(UIUtil.SURFACE);
        copy.setLineWrap(true);
        copy.setWrapStyleWord(true);
        copy.setEditable(false);
        copy.setFocusable(false);
        copy.setBorder(null);

        row.add(title, BorderLayout.NORTH);
        row.add(copy, BorderLayout.CENTER);
        return row;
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

        JButton create = UIUtil.withIcon(
                UIUtil.tealButton("Save Draft & Add Questions"), UIUtil.IconType.CHECK, 14, Color.WHITE);
        JButton clear = UIUtil.secondaryButton("Clear Form");

        create.addActionListener(e -> createQuiz());
        clear.addActionListener(e -> clearForm());

        buttons.add(create);
        buttons.add(clear);
        bar.add(buttons, BorderLayout.WEST);
        return bar;
    }

    private void createQuiz() {
        try {
            String title = titleField.getText().trim();
            String desc = descriptionArea.getText().trim();
            String durStr = durationField.getText().trim();

            if (title.isEmpty()) {
                throw new InvalidQuizException("Quiz title cannot be blank.");
            }
            int duration = Integer.parseInt(durStr);

            Quiz quiz = new Quiz(title, desc, duration);
            quizService.createQuiz(quiz, creator.getId(), creator.getRole());

            JOptionPane.showMessageDialog(this,
                    "Quiz '" + title + "' created successfully (Status: DRAFT).\n"
                            + "Now proceeding to question authoring studio.",
                    "Draft Created", JOptionPane.INFORMATION_MESSAGE);

            clearForm();
            dashboard.refreshQuizSelector();
            dashboard.openQuestionsFor(quiz.getId());

        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Duration must be a positive integer in minutes.",
                    "Input Error", JOptionPane.ERROR_MESSAGE);
        } catch (InvalidQuizException | DatabaseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Could Not Create Quiz",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void clearForm() {
        titleField.setText("");
        descriptionArea.setText("");
        lastAppliedDefaultDuration = settingsService.getDefaultDurationMinutesOrDefault();
        durationField.setText(String.valueOf(lastAppliedDefaultDuration));
    }
}
