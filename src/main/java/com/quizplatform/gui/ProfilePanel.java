package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidUserException;
import com.quizplatform.model.Participant;
import com.quizplatform.service.UserService;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.time.format.DateTimeFormatter;

/**
 * Scholar Studio participant profile and account settings panel.
 * Supports a clean read-only account overview and a validated edit workflow
 * while preserving all UserService update, password hashing, and dashboard header hooks.
 */
public class ProfilePanel extends JPanel {

    private static final DateTimeFormatter MEMBER_DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy");

    private final ParticipantDashboard dashboard;
    private final Participant participant;
    private final UserService userService = new UserService();

    // ---- Mode & dynamic identity widgets ----
    private final CardLayout bodyCardLayout = new CardLayout();
    private final JPanel bodyCardContainer = new JPanel(bodyCardLayout);
    private final CardLayout footerCardLayout = new CardLayout();
    private final JPanel footerCardContainer = new JPanel(footerCardLayout);

    private JLabel identityAvatarLabel;
    private final JLabel identityNameLabel = new JLabel("-");
    private final JLabel identityEmailLabel = new JLabel("-");
    private final JPanel identityRoleBadgeSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));

    // ---- Read-only summary values ----
    private final JLabel viewAccountIdValue = new JLabel("-");
    private final JLabel viewNameValue = new JLabel("-");
    private final JLabel viewEmailValue = new JLabel("-");
    private final JLabel viewRoleValue = new JLabel("-");
    private final JLabel viewMemberSinceValue = new JLabel("-");
    private final JLabel viewPasswordValue = new JLabel("Protected with SHA-256 hashing");

    // ---- Edit form fields (preserving secure JPasswordField inputs) ----
    private final JTextField nameField = new JTextField(22);
    private final JTextField emailField = new JTextField(22);
    private final JPasswordField newPasswordField = new JPasswordField(22);
    private final JPasswordField confirmPasswordField = new JPasswordField(22);
    private final JLabel validationMessageLabel = new JLabel(" ");
    private final JLabel footerHintLabel = new JLabel("Read-only profile overview");

    public ProfilePanel(ParticipantDashboard dashboard, Participant participant) {
        this.dashboard = dashboard;
        this.participant = participant;
        setLayout(new BorderLayout(0, UIUtil.SPACE_SM));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        add(buildIdentityHeaderCard(), BorderLayout.NORTH);
        add(buildBodyWorkspace(), BorderLayout.CENTER);
        add(buildFooterBar(), BorderLayout.SOUTH);

        loadValues();
        enterReadOnlyMode();
    }

    private JPanel buildIdentityHeaderCard() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setAccent(UIUtil.ACCENT, UIUtil.AccentPosition.LEFT);
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_SM, UIUtil.SPACE_XL, UIUtil.SPACE_SM, UIUtil.SPACE_XL));

        identityRoleBadgeSlot.setOpaque(false);
        String roleLabel = (participant.getRole() != null && participant.getRole().getLabel() != null)
                ? participant.getRole().getLabel() : "Participant";
        identityRoleBadgeSlot.add(UIUtil.statusBadge(roleLabel));

        card.add(UIUtil.numberedSectionHeader(
                "01",
                "My Profile",
                "Manage your profile details and credentials",
                identityRoleBadgeSlot), BorderLayout.NORTH);

        // Identity strip: circular initials avatar + name + email + login ID caption
        JPanel identityRow = new JPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        identityRow.setBackground(UIUtil.SURFACE);

        identityAvatarLabel = UIUtil.initialsAvatar(resolveDisplayName(), UIUtil.ACCENT, 48);

        JPanel textCol = new JPanel(new GridBagLayout());
        textCol.setBackground(UIUtil.SURFACE);
        GridBagConstraints tc = new GridBagConstraints();
        tc.gridx = 0;
        tc.weightx = 1.0;
        tc.fill = GridBagConstraints.HORIZONTAL;
        tc.anchor = GridBagConstraints.WEST;

        identityNameLabel.setFont(UIUtil.subTitleFont());
        identityNameLabel.setForeground(UIUtil.TEXT);

        identityEmailLabel.setFont(UIUtil.smallFont());
        identityEmailLabel.setForeground(UIUtil.TEXT_MUTED);

        tc.gridy = 0;
        textCol.add(identityNameLabel, tc);
        tc.gridy = 1;
        tc.insets = new Insets(2, 0, 0, 0);
        textCol.add(identityEmailLabel, tc);

        identityRow.add(identityAvatarLabel, BorderLayout.WEST);
        identityRow.add(textCol, BorderLayout.CENTER);
        card.add(identityRow, BorderLayout.CENTER);

        return card;
    }

    private JScrollPane buildBodyWorkspace() {
        bodyCardContainer.setBackground(UIUtil.BACKGROUND);
        bodyCardContainer.add(buildReadOnlyOverview(), "view");
        bodyCardContainer.add(buildEditForm(), "edit");

        JPanel scrollHost = new ViewportWidthPanel();
        scrollHost.setLayout(new BorderLayout());
        scrollHost.setBackground(UIUtil.BACKGROUND);
        scrollHost.add(bodyCardContainer, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(
                scrollHost,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(UIUtil.BACKGROUND);
        return scroll;
    }

    private JPanel buildReadOnlyOverview() {
        JPanel split = new JPanel(new GridBagLayout());
        split.setBackground(UIUtil.BACKGROUND);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1.0;

        // Left: Grouped Account Identity details (chalk-white bordered surface)
        JPanel accountCard = new JPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        accountCard.setBackground(UIUtil.SURFACE);
        accountCard.setMinimumSize(new Dimension(0, 0));
        accountCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_SM, UIUtil.SPACE_XL, UIUtil.SPACE_SM, UIUtil.SPACE_XL)));
        accountCard.add(UIUtil.numberedSectionHeader(
                "02", "Account Identity", "Registered profile information", null), BorderLayout.NORTH);

        JPanel accountRows = new JPanel(new GridBagLayout());
        accountRows.setBackground(UIUtil.SURFACE);
        GridBagConstraints rc = new GridBagConstraints();
        rc.gridx = 0;
        rc.weightx = 1.0;
        rc.fill = GridBagConstraints.HORIZONTAL;
        rc.anchor = GridBagConstraints.NORTHWEST;

        rc.gridy = 0;
        rc.insets = new Insets(0, 0, UIUtil.SPACE_XS, 0);
        accountRows.add(buildDetailRow("DISPLAY NAME", viewNameValue, UIUtil.SURFACE, true), rc);

        rc.gridy = 1;
        rc.insets = new Insets(0, 0, UIUtil.SPACE_XS, 0);
        accountRows.add(buildDetailRow("REGISTERED EMAIL", viewEmailValue, UIUtil.SURFACE, true), rc);

        rc.gridy = 2;
        rc.insets = new Insets(0, 0, 0, 0);
        accountRows.add(buildDetailRow("ACCOUNT ID", viewAccountIdValue, UIUtil.SURFACE, false), rc);

        accountCard.add(accountRows, BorderLayout.CENTER);

        // Right: Flat Security & Access group (elevated ice surface)
        JPanel securityCard = new JPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        securityCard.setBackground(UIUtil.SURFACE_ELEVATED);
        securityCard.setMinimumSize(new Dimension(0, 0));
        securityCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_SM, UIUtil.SPACE_XL, UIUtil.SPACE_SM, UIUtil.SPACE_XL)));
        securityCard.add(UIUtil.numberedSectionHeader(
                "03", "Access & Security", "Role permissions & credentials", null), BorderLayout.NORTH);

        JPanel secRows = new JPanel(new GridBagLayout());
        secRows.setBackground(UIUtil.SURFACE_ELEVATED);

        rc.gridy = 0;
        rc.insets = new Insets(0, 0, UIUtil.SPACE_XS, 0);
        secRows.add(buildDetailRow("ASSIGNED ROLE", viewRoleValue, UIUtil.SURFACE_ELEVATED, true), rc);

        rc.gridy = 1;
        rc.insets = new Insets(0, 0, UIUtil.SPACE_XS, 0);
        secRows.add(buildDetailRow("MEMBER SINCE", viewMemberSinceValue, UIUtil.SURFACE_ELEVATED, true), rc);

        rc.gridy = 2;
        rc.insets = new Insets(0, 0, 0, 0);
        secRows.add(buildDetailRow("PASSWORD", viewPasswordValue, UIUtil.SURFACE_ELEVATED, false), rc);

        securityCard.add(secRows, BorderLayout.CENTER);

        gc.gridx = 0;
        gc.weightx = 0.54;
        gc.insets = new Insets(0, 0, 0, UIUtil.SPACE_MD);
        split.add(accountCard, gc);

        gc.gridx = 1;
        gc.weightx = 0.46;
        gc.insets = new Insets(0, 0, 0, 0);
        split.add(securityCard, gc);

        return split;
    }

    private JPanel buildDetailRow(String caption, JLabel valueLabel, Color bg, boolean divider) {
        JPanel row = new JPanel(new BorderLayout(0, 2));
        row.setBackground(bg);
        row.setBorder(divider
                ? BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, UIUtil.BORDER),
                        BorderFactory.createEmptyBorder(0, 0, UIUtil.SPACE_SM, 0))
                : BorderFactory.createEmptyBorder(0, 0, 0, 0));

        JLabel cap = new JLabel(caption);
        cap.setFont(new Font("Segoe UI", Font.BOLD, 10));
        cap.setForeground(UIUtil.TEXT_MUTED);

        valueLabel.setFont(UIUtil.normalFont());
        valueLabel.setForeground(UIUtil.TEXT);
        valueLabel.setMinimumSize(new Dimension(0, 18));

        row.add(cap, BorderLayout.NORTH);
        row.add(valueLabel, BorderLayout.CENTER);
        return row;
    }

    private JPanel buildEditForm() {
        JPanel surface = new JPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        surface.setBackground(UIUtil.SURFACE);
        surface.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_SM, UIUtil.SPACE_XL, UIUtil.SPACE_SM, UIUtil.SPACE_XL)));

        surface.add(UIUtil.numberedSectionHeader(
                "02",
                "Edit Profile & Security",
                "Email is fixed as your unique login ID; leave password blank to keep current credentials",
                null), BorderLayout.NORTH);

        JPanel formGrid = new JPanel(new GridBagLayout());
        formGrid.setBackground(UIUtil.SURFACE);

        GridBagConstraints gc = new GridBagConstraints();
        gc.anchor = GridBagConstraints.WEST;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.weightx = 0.5;

        emailField.setEditable(false);
        UIUtil.styleField(nameField);
        UIUtil.styleField(emailField);
        UIUtil.styleField(newPasswordField);
        UIUtil.styleField(confirmPasswordField);

        Dimension fieldDim = new Dimension(240, UIUtil.INPUT_HEIGHT);
        nameField.setPreferredSize(fieldDim);
        emailField.setPreferredSize(fieldDim);
        newPasswordField.setPreferredSize(fieldDim);
        confirmPasswordField.setPreferredSize(fieldDim);

        // Two clean grouped columns: Left = Account Info, Right = Security Credentials
        JPanel leftGroup = createFormGroup(
                "ACCOUNT DETAILS",
                "Display Name", nameField,
                "Registered Email (Fixed)", emailField,
                null);

        JLabel pwHint = UIUtil.mutedLabel("Minimum 6 characters when changing password.");
        JPanel rightGroup = createFormGroup(
                "PASSWORD UPDATE (OPTIONAL)",
                "New Password", newPasswordField,
                "Confirm New Password", confirmPasswordField,
                pwHint);

        gc.gridy = 0;
        gc.gridx = 0;
        gc.insets = new Insets(0, 0, UIUtil.SPACE_SM, UIUtil.SPACE_LG);
        formGrid.add(leftGroup, gc);

        gc.gridx = 1;
        gc.insets = new Insets(0, 0, UIUtil.SPACE_SM, 0);
        formGrid.add(rightGroup, gc);

        validationMessageLabel.setFont(UIUtil.smallBoldFont());
        validationMessageLabel.setForeground(UIUtil.DANGER);
        gc.gridy = 1;
        gc.gridx = 0;
        gc.gridwidth = 2;
        gc.insets = new Insets(2, 0, 0, 0);
        formGrid.add(validationMessageLabel, gc);

        surface.add(formGrid, BorderLayout.CENTER);
        return surface;
    }

    private JPanel createFormGroup(String heading, String label1, java.awt.Component comp1,
                                   String label2, java.awt.Component comp2, JLabel extraHint) {
        JPanel group = new JPanel(new GridBagLayout());
        group.setBackground(UIUtil.SURFACE_ELEVATED);
        group.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_SM, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG)));

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.WEST;

        JLabel title = new JLabel(heading);
        title.setFont(new Font("Segoe UI", Font.BOLD, 11));
        title.setForeground(UIUtil.PRIMARY);

        gc.gridy = 0;
        gc.insets = new Insets(0, 0, UIUtil.SPACE_SM, 0);
        group.add(title, gc);

        gc.gridy = 1;
        gc.insets = new Insets(0, 0, 2, 0);
        group.add(UIUtil.fieldLabel(label1), gc);

        gc.gridy = 2;
        gc.insets = new Insets(0, 0, UIUtil.SPACE_SM, 0);
        group.add(comp1, gc);

        gc.gridy = 3;
        gc.insets = new Insets(0, 0, 2, 0);
        group.add(UIUtil.fieldLabel(label2), gc);

        gc.gridy = 4;
        gc.insets = new Insets(0, 0, extraHint != null ? UIUtil.SPACE_XS : 0, 0);
        group.add(comp2, gc);

        if (extraHint != null) {
            gc.gridy = 5;
            gc.insets = new Insets(2, 0, 0, 0);
            group.add(extraHint, gc);
        }

        return group;
    }

    private JPanel buildFooterBar() {
        JPanel bar = new JPanel(new BorderLayout(UIUtil.SPACE_MD, 0));
        bar.setBackground(UIUtil.SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(
                        UIUtil.SPACE_SM, UIUtil.SPACE_LG, UIUtil.SPACE_SM, UIUtil.SPACE_LG)));

        // Read-only footer actions
        JPanel viewActions = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        viewActions.setBackground(UIUtil.SURFACE);
        JButton editBtn = withVectorIcon(
                UIUtil.primaryButton("Edit Profile"), UIUtil.IconType.PROFILE, 15, Color.WHITE);
        editBtn.addActionListener(e -> enterEditMode());
        viewActions.add(editBtn);

        // Edit-mode footer actions
        JPanel editActions = new JPanel(new FlowLayout(FlowLayout.LEFT, UIUtil.SPACE_SM, 0));
        editActions.setBackground(UIUtil.SURFACE);
        JButton saveBtn = withVectorIcon(
                UIUtil.successButton("Save Profile Changes"), UIUtil.IconType.CHECK, 15, Color.WHITE);
        JButton reloadBtn = withVectorIcon(
                UIUtil.secondaryButton("Reset Changes"), UIUtil.IconType.REFRESH, 14, UIUtil.TEXT);
        JButton cancelBtn = withVectorIcon(
                UIUtil.secondaryButton("Cancel"), UIUtil.IconType.CLOSE, 13, UIUtil.TEXT);

        saveBtn.addActionListener(e -> saveProfile());
        reloadBtn.addActionListener(e -> {
            loadValues();
            validationMessageLabel.setText(" ");
        });
        cancelBtn.addActionListener(e -> {
            loadValues();
            enterReadOnlyMode();
        });

        editActions.add(saveBtn);
        editActions.add(reloadBtn);
        editActions.add(cancelBtn);

        footerCardContainer.setBackground(UIUtil.SURFACE);
        footerCardContainer.add(viewActions, "view");
        footerCardContainer.add(editActions, "edit");

        footerHintLabel.setFont(UIUtil.smallFont());
        footerHintLabel.setForeground(UIUtil.TEXT_MUTED);
        footerHintLabel.setHorizontalAlignment(SwingConstants.RIGHT);
        footerHintLabel.setMinimumSize(new Dimension(0, 20));

        bar.add(footerCardContainer, BorderLayout.WEST);
        bar.add(footerHintLabel, BorderLayout.CENTER);
        return bar;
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

    private void enterReadOnlyMode() {
        validationMessageLabel.setText(" ");
        footerHintLabel.setText("Click 'Edit Profile' to modify your name or password");
        bodyCardLayout.show(bodyCardContainer, "view");
        footerCardLayout.show(footerCardContainer, "view");
    }

    private void enterEditMode() {
        loadValues();
        validationMessageLabel.setText(" ");
        footerHintLabel.setText("Changes take effect across your learning portal upon save");
        bodyCardLayout.show(bodyCardContainer, "edit");
        footerCardLayout.show(footerCardContainer, "edit");
        nameField.requestFocusInWindow();
    }

    private String resolveDisplayName() {
        if (participant == null || participant.getName() == null || participant.getName().isBlank()) {
            return "Participant";
        }
        return participant.getName().trim();
    }

    private String resolveEmailText() {
        if (participant == null || participant.getEmail() == null || participant.getEmail().isBlank()) {
            return "Email not provided";
        }
        return participant.getEmail().trim();
    }

    private void refreshIdentitySummary() {
        String displayName = resolveDisplayName();
        String emailText = resolveEmailText();
        String roleText = (participant != null && participant.getRole() != null)
                ? participant.getRole().getLabel() : "Participant";

        identityNameLabel.setText(displayName);
        identityEmailLabel.setText(emailText);
        if (identityAvatarLabel != null) {
            identityAvatarLabel.setText(UIUtil.extractInitials(displayName));
            identityAvatarLabel.revalidate();
            identityAvatarLabel.repaint();
        }

        viewNameValue.setText(displayName);
        viewEmailValue.setText(emailText);
        viewRoleValue.setText(roleText);
        viewAccountIdValue.setText(participant != null && participant.getId() > 0 ? "#" + participant.getId() : "Unassigned");
        if (participant != null && participant.getCreatedAt() != null) {
            viewMemberSinceValue.setText(MEMBER_DATE_FORMAT.format(participant.getCreatedAt()));
            viewMemberSinceValue.setForeground(UIUtil.TEXT);
        } else {
            viewMemberSinceValue.setText("Not available");
            viewMemberSinceValue.setForeground(UIUtil.TEXT_MUTED);
        }
    }

    private void loadValues() {
        nameField.setText(participant != null && participant.getName() != null ? participant.getName() : "");
        emailField.setText(participant != null && participant.getEmail() != null ? participant.getEmail() : "");
        newPasswordField.setText("");
        confirmPasswordField.setText("");
        refreshIdentitySummary();
    }

    private void saveProfile() {
        validationMessageLabel.setText(" ");
        try {
            String newPassword = new String(newPasswordField.getPassword());
            String confirm = new String(confirmPasswordField.getPassword());
            if (!newPassword.isEmpty() && !newPassword.equals(confirm)) {
                throw new InvalidUserException("Password confirmation does not match new password.");
            }
            Participant updated = new Participant(participant.getId(),
                    nameField.getText().trim(), participant.getEmail(), newPassword);
            userService.updateUser(updated);

            participant.setName(updated.getName());
            loadValues();
            if (dashboard != null) {
                dashboard.updateProfileHeader(updated.getName());
            }
            JOptionPane.showMessageDialog(this, "Profile updated successfully.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            if (dashboard != null) {
                dashboard.refreshStatistics();
            }
            enterReadOnlyMode();
        } catch (InvalidUserException | DatabaseException e) {
            validationMessageLabel.setText(e.getMessage());
            JOptionPane.showMessageDialog(this, e.getMessage(), "Update Failed",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Tracks JScrollPane viewport width so profile cards and form inputs scale cleanly. */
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
