package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.exception.InvalidUserException;
import com.quizplatform.model.Admin;
import com.quizplatform.model.Participant;
import com.quizplatform.model.QuizCreator;
import com.quizplatform.model.Role;
import com.quizplatform.model.User;
import com.quizplatform.service.UserService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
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
 * Scholar Studio Admin screen for creating, updating, filtering, and deleting users.
 * Preserves self-deletion and self-demotion safeguards via UserService.
 */
public class UserManagementPanel extends JPanel {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yy");

    private final UserService userService = new UserService();

    private final JTextField searchField = new JTextField(18);
    private final JButton clearSearchButton = UIUtil.compactSecondaryButton("Clear");
    private final JPanel countBadgeSlot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));

    private final JTextField nameField = new JTextField(18);
    private final JTextField emailField = new JTextField(18);
    private final JPasswordField passwordField = new JPasswordField(18);
    private final JComboBox<Role> roleCombo = new JComboBox<>(Role.values());
    private final JLabel selectedStatusLabel = new JLabel("New");
    private final JLabel selfGuardNotice = new JLabel(" ");

    private final DefaultTableModel tableModel =
            UIUtil.emptyModel("ID", "Name", "Email", "Role", "Joined");
    private final JTable table = UIUtil.readOnlyTable(tableModel);
    private final CardLayout tableCardLayout = new CardLayout();
    private final JPanel tableCardContainer = new JPanel(tableCardLayout);

    private final int currentAdminId;
    private List<User> allUsers = new ArrayList<>();
    private List<User> filteredUsers = new ArrayList<>();
    private int selectedUserId = -1;

    public UserManagementPanel() {
        this(-1);
    }

    public UserManagementPanel(int currentAdminId) {
        this.currentAdminId = currentAdminId;
        setLayout(new BorderLayout(0, UIUtil.SPACE_MD));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        add(buildHeaderSurface(), BorderLayout.NORTH);
        add(buildSplitWorkspace(), BorderLayout.CENTER);
        add(buildActionBar(), BorderLayout.SOUTH);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                fillFormFromSelection();
            }
        });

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

    private JPanel buildHeaderSurface() {
        UIUtil.RoundedCardPanel surface = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        surface.setAccent(UIUtil.ADMIN_INDIGO, UIUtil.AccentPosition.LEFT);
        surface.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        countBadgeSlot.setOpaque(false);
        surface.add(UIUtil.numberedSectionHeader(
                "01",
                "User Account Management",
                "Manage registered platform accounts, assign roles, and enforce administrator safeguards",
                countBadgeSlot), BorderLayout.NORTH);

        JPanel toolbar = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        toolbar.setOpaque(false);

        JPanel searchLeft = new JPanel(new BorderLayout(UIUtil.SPACE_SM, 0));
        searchLeft.setOpaque(false);

        JLabel searchLbl = new JLabel("Filter Users",
                UIUtil.vectorIcon(UIUtil.IconType.SEARCH, 14, UIUtil.TEXT_SECONDARY),
                SwingConstants.LEFT);
        searchLbl.setIconTextGap(6);
        searchLbl.setFont(UIUtil.labelFont());
        searchLbl.setForeground(UIUtil.TEXT_SECONDARY);

        UIUtil.styleField(searchField);
        searchField.setPreferredSize(new Dimension(220, UIUtil.INPUT_HEIGHT));
        searchField.setToolTipText("Filter by user name, email address, or role");

        searchLeft.add(searchLbl, BorderLayout.WEST);
        searchLeft.add(searchField, BorderLayout.CENTER);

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

        JPanel rightBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, UIUtil.SPACE_SM, 0));
        rightBtns.setOpaque(false);
        rightBtns.add(clearSearchButton);
        rightBtns.add(refreshBtn);

        toolbar.add(searchLeft, BorderLayout.CENTER);
        toolbar.add(rightBtns, BorderLayout.EAST);
        surface.add(toolbar, BorderLayout.SOUTH);

        return surface;
    }

    private JPanel buildSplitWorkspace() {
        JPanel split = new JPanel(new GridBagLayout());
        split.setBackground(UIUtil.BACKGROUND);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridy = 0;
        gc.fill = GridBagConstraints.BOTH;
        gc.weighty = 1.0;

        // Left: Users Table (58%)
        gc.gridx = 0;
        gc.weightx = 0.58;
        gc.insets = new Insets(0, 0, 0, UIUtil.SPACE_MD);
        split.add(buildTableCard(), gc);

        // Right: Account Form (42%)
        gc.gridx = 1;
        gc.weightx = 0.42;
        gc.insets = new Insets(0, 0, 0, 0);
        split.add(buildEditorCard(), gc);

        return split;
    }

    private JPanel buildTableCard() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setMinimumSize(new Dimension(0, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        card.add(UIUtil.sectionHeader("Registered Accounts", "Select any row to edit details or change role"), BorderLayout.NORTH);

        JScrollPane scroll = UIUtil.scroll(table);

        JPanel empty = UIUtil.emptyState(
                UIUtil.vectorIcon(UIUtil.IconType.USERS, 30, UIUtil.TEXT_SUBTLE),
                "No Matching Users",
                "Try clearing the filter or create a new user account.");

        tableCardContainer.setOpaque(false);
        tableCardContainer.add(scroll, "table");
        tableCardContainer.add(empty, "empty");
        tableCardLayout.show(tableCardContainer, "table");

        card.add(tableCardContainer, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildEditorCard() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setMinimumSize(new Dimension(0, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        selectedStatusLabel.setFont(UIUtil.smallBoldFont());
        selectedStatusLabel.setForeground(UIUtil.PRIMARY);
        card.add(UIUtil.numberedSectionHeader(
                "02",
                "Account Editor",
                "Create a new account or update selection",
                selectedStatusLabel), BorderLayout.NORTH);

        JPanel formContent = new UIUtil.ViewportWidthPanel();
        formContent.setLayout(new GridBagLayout());
        formContent.setBackground(UIUtil.SURFACE);

        UIUtil.styleField(nameField);
        UIUtil.styleField(emailField);
        UIUtil.styleCombo(roleCombo);
        JPanel passwordRow = UIUtil.passwordFieldWithToggle(passwordField);

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.WEST;

        gc.gridy = 0;
        gc.insets = new Insets(2, 0, 2, 0);
        formContent.add(UIUtil.fieldLabel("Full Name"), gc);
        gc.gridy = 1;
        gc.insets = new Insets(0, 0, 8, 0);
        formContent.add(nameField, gc);

        gc.gridy = 2;
        gc.insets = new Insets(0, 0, 2, 0);
        formContent.add(UIUtil.fieldLabel("Email Address"), gc);
        gc.gridy = 3;
        gc.insets = new Insets(0, 0, 8, 0);
        formContent.add(emailField, gc);

        gc.gridy = 4;
        gc.insets = new Insets(0, 0, 2, 0);
        formContent.add(UIUtil.fieldLabel("Password"), gc);
        gc.gridy = 5;
        gc.insets = new Insets(0, 0, 2, 0);
        formContent.add(passwordRow, gc);

        JLabel pwHint = UIUtil.mutedLabel("Leave blank during update to keep the existing password (min 6 chars).");
        gc.gridy = 6;
        gc.insets = new Insets(0, 0, 8, 0);
        formContent.add(pwHint, gc);

        gc.gridy = 7;
        gc.insets = new Insets(0, 0, 2, 0);
        formContent.add(UIUtil.fieldLabel("Assigned Role"), gc);
        gc.gridy = 8;
        gc.insets = new Insets(0, 0, 8, 0);
        formContent.add(roleCombo, gc);

        selfGuardNotice.setFont(UIUtil.smallBoldFont());
        selfGuardNotice.setForeground(UIUtil.WARNING_TEXT);
        selfGuardNotice.setMinimumSize(new Dimension(0, 18));
        gc.gridy = 9;
        gc.insets = new Insets(2, 0, 0, 0);
        formContent.add(selfGuardNotice, gc);

        JPanel formWrapper = new UIUtil.ViewportWidthPanel();
        formWrapper.setLayout(new BorderLayout());
        formWrapper.setBackground(UIUtil.SURFACE);
        formWrapper.add(formContent, BorderLayout.NORTH);

        JScrollPane formScroll = UIUtil.verticalScroll(formWrapper);
        formScroll.getViewport().setBackground(UIUtil.SURFACE);
        card.add(formScroll, BorderLayout.CENTER);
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

        JButton create = UIUtil.withIcon(UIUtil.successButton("Create User"), UIUtil.IconType.CREATE, 14, Color.WHITE);
        JButton update = UIUtil.withIcon(UIUtil.primaryButton("Update User"), UIUtil.IconType.CHECK, 14, Color.WHITE);
        JButton clear = UIUtil.secondaryButton("Clear Form");

        create.addActionListener(e -> createUser());
        update.addActionListener(e -> updateUser());
        clear.addActionListener(e -> clearForm());

        left.add(create);
        left.add(update);
        left.add(clear);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.setBackground(UIUtil.SURFACE);
        JButton delete = UIUtil.withIcon(UIUtil.dangerButton("Delete User"), UIUtil.IconType.CLOSE, 13, Color.WHITE);
        delete.addActionListener(e -> deleteUser());
        right.add(delete);

        bar.add(left, BorderLayout.WEST);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private void configureTable() {
        table.setRowHeight(36);
        TableColumnModel cols = table.getColumnModel();
        cols.getColumn(0).setPreferredWidth(44);
        cols.getColumn(0).setMaxWidth(54);
        cols.getColumn(0).setCellRenderer(UIUtil.monoCellRenderer());

        cols.getColumn(1).setPreferredWidth(115);
        cols.getColumn(2).setPreferredWidth(135);

        cols.getColumn(3).setPreferredWidth(122);
        cols.getColumn(3).setMinWidth(112);
        cols.getColumn(3).setCellRenderer(UIUtil.statusBadgeRenderer());

        cols.getColumn(4).setPreferredWidth(76);
        cols.getColumn(4).setCellRenderer(UIUtil.centeredCellRenderer());
    }

    private void updateCountBadge(int shown, int total) {
        countBadgeSlot.removeAll();
        String label = shown == total ? (total + " Users") : (shown + " of " + total + " Users");
        countBadgeSlot.add(UIUtil.badge(label, UIUtil.ACCENT_SOFT, UIUtil.PRIMARY));
        countBadgeSlot.revalidate();
        countBadgeSlot.repaint();
    }

    public void refreshTable() {
        try {
            allUsers = userService.getAllUsers();
            applyFilter();
        } catch (DatabaseException e) {
            JOptionPane.showMessageDialog(this, "Could not load users:\n" + e.getMessage(),
                    "Database error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void applyFilter() {
        String filter = searchField.getText().trim().toLowerCase();
        clearSearchButton.setEnabled(!filter.isEmpty());

        filteredUsers = allUsers.stream()
                .filter(u -> filter.isEmpty()
                        || u.getName().toLowerCase().contains(filter)
                        || u.getEmail().toLowerCase().contains(filter)
                        || u.getRole().name().toLowerCase().contains(filter)
                        || u.getRole().getLabel().toLowerCase().contains(filter))
                .toList();

        tableModel.setRowCount(0);
        for (User user : filteredUsers) {
            tableModel.addRow(new Object[]{
                    "#" + user.getId(),
                    user.getName(),
                    user.getEmail(),
                    user.getRole().getLabel(),
                    user.getCreatedAt() == null ? "-" : DATE_FORMAT.format(user.getCreatedAt())
            });
        }
        updateCountBadge(filteredUsers.size(), allUsers.size());
        tableCardLayout.show(tableCardContainer, filteredUsers.isEmpty() ? "empty" : "table");
    }

    private void fillFormFromSelection() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= filteredUsers.size()) {
            return;
        }
        User selected = filteredUsers.get(row);
        selectedUserId = selected.getId();
        nameField.setText(selected.getName());
        emailField.setText(selected.getEmail());
        passwordField.setText("");
        roleCombo.setSelectedItem(selected.getRole());

        selectedStatusLabel.setText("Editing #" + selectedUserId);
        if (currentAdminId > 0 && selectedUserId == currentAdminId) {
            selfGuardNotice.setText("Active Admin account: self-deletion & demotion are protected.");
            selfGuardNotice.setIcon(UIUtil.vectorIcon(UIUtil.IconType.LOCK, 13, UIUtil.WARNING));
        } else {
            selfGuardNotice.setText(" ");
            selfGuardNotice.setIcon(null);
        }
    }

    private void clearForm() {
        selectedUserId = -1;
        nameField.setText("");
        emailField.setText("");
        passwordField.setText("");
        roleCombo.setSelectedIndex(0);
        selectedStatusLabel.setText("New");
        selfGuardNotice.setText(" ");
        selfGuardNotice.setIcon(null);
        table.clearSelection();
    }

    private User buildUserFromForm(int id) throws InvalidUserException {
        Role role = (Role) roleCombo.getSelectedItem();
        if (role == null) {
            throw new InvalidUserException("Please select a role.");
        }
        String name = nameField.getText().trim();
        String email = emailField.getText().trim();
        String password = new String(passwordField.getPassword()).trim();
        return switch (role) {
            case ADMIN -> new Admin(id, name, email, password);
            case QUIZ_CREATOR -> new QuizCreator(id, name, email, password);
            case PARTICIPANT -> new Participant(id, name, email, password);
        };
    }

    private void createUser() {
        try {
            User user = buildUserFromForm(0);
            userService.createUser(user);
            JOptionPane.showMessageDialog(this,
                    "User created successfully:\n" + user.getName() + " (" + user.getRole().getLabel() + ")",
                    "Success", JOptionPane.INFORMATION_MESSAGE);
            clearForm();
            refreshTable();
        } catch (InvalidUserException | DatabaseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Create Failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void updateUser() {
        if (selectedUserId <= 0) {
            JOptionPane.showMessageDialog(this, "Select a user from the table first.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            User user = buildUserFromForm(selectedUserId);
            if (currentAdminId > 0) {
                userService.updateUser(user, currentAdminId, Role.ADMIN);
            } else {
                userService.updateUser(user);
            }
            JOptionPane.showMessageDialog(this, "User updated successfully.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            clearForm();
            refreshTable();
        } catch (InvalidUserException | DatabaseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Update Failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void deleteUser() {
        if (selectedUserId <= 0) {
            JOptionPane.showMessageDialog(this, "Select a user from the table first.",
                    "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (currentAdminId > 0 && selectedUserId == currentAdminId) {
            JOptionPane.showMessageDialog(this,
                    "You cannot delete your own currently active administrator account.",
                    "Action Blocked", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int choice = JOptionPane.showConfirmDialog(this,
                "Delete user #" + selectedUserId + " (" + emailField.getText() + ")?\nThis action cannot be undone.",
                "Confirm Delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            if (currentAdminId > 0) {
                userService.deleteUser(selectedUserId, currentAdminId, Role.ADMIN);
            } else {
                userService.deleteUser(selectedUserId);
            }
            JOptionPane.showMessageDialog(this, "User deleted successfully.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            clearForm();
            refreshTable();
        } catch (InvalidUserException | DatabaseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Delete Failed", JOptionPane.ERROR_MESSAGE);
        }
    }
}
