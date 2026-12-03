package com.quizplatform.gui;

import com.quizplatform.exception.DatabaseException;
import com.quizplatform.model.SystemSetting;
import com.quizplatform.service.SystemSettingsService;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumnModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * Scholar Studio Admin screen: Platform configuration settings
 * (default duration, pass percentage, timer toggle, platform name).
 */
public class SystemSettingsPanel extends JPanel {

    private final SystemSettingsService settingsService = new SystemSettingsService();

    private final JTextField keyField = new JTextField(20);
    private final JTextField valueField = new JTextField(20);
    private final JTextArea constraintHintLabel = new JTextArea("Select a setting from the table to edit its value.");

    private final DefaultTableModel tableModel =
            UIUtil.emptyModel("Configuration Key", "Value", "System Description");
    private final JTable table = UIUtil.readOnlyTable(tableModel);

    public SystemSettingsPanel() {
        setLayout(new BorderLayout(0, UIUtil.SPACE_MD));
        setBackground(UIUtil.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_XL, UIUtil.SPACE_MD, UIUtil.SPACE_XL));

        add(buildHeaderSurface(), BorderLayout.NORTH);
        add(buildSplitWorkspace(), BorderLayout.CENTER);
        add(buildActionBar(), BorderLayout.SOUTH);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                populateSelectedSetting();
            }
        });

        configureTable();
        refreshTable();
    }

    private JPanel buildHeaderSurface() {
        JButton refreshBtn = UIUtil.withIcon(
                UIUtil.compactSecondaryButton("Refresh Settings"), UIUtil.IconType.REFRESH, 13, UIUtil.TEXT);
        refreshBtn.addActionListener(e -> refreshTable());

        return UIUtil.sectionSurface(
                "01",
                "Global System Settings",
                "Configure default duration, pass threshold, timer mode, and branding",
                UIUtil.ADMIN_INDIGO,
                refreshBtn);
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
        split.add(buildEditorCard(), gc);

        return split;
    }

    private JPanel buildTableCard() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_SM));
        card.setMinimumSize(new Dimension(0, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        card.add(UIUtil.sectionHeader("Configuration Registry", "Click any row to edit its live parameter"), BorderLayout.NORTH);
        JScrollPane scroll = UIUtil.scroll(table);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildEditorCard() {
        UIUtil.RoundedCardPanel card = new UIUtil.RoundedCardPanel(new BorderLayout(0, UIUtil.SPACE_MD));
        card.setMinimumSize(new Dimension(0, 0));
        card.setBorder(BorderFactory.createEmptyBorder(
                UIUtil.SPACE_MD, UIUtil.SPACE_LG, UIUtil.SPACE_MD, UIUtil.SPACE_LG));

        card.add(UIUtil.numberedSectionHeader("02", "Setting Editor", "Changes apply immediately across the platform", null), BorderLayout.NORTH);

        JPanel form = new UIUtil.ViewportWidthPanel();
        form.setLayout(new GridBagLayout());
        form.setBackground(UIUtil.SURFACE);

        UIUtil.styleField(keyField);
        UIUtil.styleField(valueField);
        keyField.setFont(UIUtil.monoFont());

        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.weightx = 1.0;
        gc.fill = GridBagConstraints.HORIZONTAL;
        gc.anchor = GridBagConstraints.WEST;

        gc.gridy = 0;
        gc.insets = new Insets(2, 0, 2, 0);
        form.add(UIUtil.fieldLabel("Setting Key"), gc);
        gc.gridy = 1;
        gc.insets = new Insets(0, 0, 10, 0);
        form.add(keyField, gc);

        gc.gridy = 2;
        gc.insets = new Insets(0, 0, 2, 0);
        form.add(UIUtil.fieldLabel("Setting Value"), gc);
        gc.gridy = 3;
        gc.insets = new Insets(0, 0, 10, 0);
        form.add(valueField, gc);

        JPanel hintBox = new JPanel(new BorderLayout());
        hintBox.setBackground(UIUtil.SURFACE_ELEVATED);
        hintBox.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(UIUtil.BORDER, 1),
                BorderFactory.createEmptyBorder(UIUtil.SPACE_SM, UIUtil.SPACE_MD, UIUtil.SPACE_SM, UIUtil.SPACE_MD)));
        constraintHintLabel.setFont(UIUtil.smallFont());
        constraintHintLabel.setForeground(UIUtil.TEXT_MUTED);
        constraintHintLabel.setBackground(UIUtil.SURFACE_ELEVATED);
        constraintHintLabel.setLineWrap(true);
        constraintHintLabel.setWrapStyleWord(true);
        constraintHintLabel.setEditable(false);
        constraintHintLabel.setFocusable(false);
        constraintHintLabel.setBorder(null);
        hintBox.add(constraintHintLabel, BorderLayout.CENTER);

        gc.gridy = 4;
        gc.insets = new Insets(4, 0, 0, 0);
        form.add(hintBox, gc);

        JPanel northWrap = new UIUtil.ViewportWidthPanel();
        northWrap.setLayout(new BorderLayout());
        northWrap.setBackground(UIUtil.SURFACE);
        northWrap.add(form, BorderLayout.NORTH);

        JScrollPane formScroll = UIUtil.verticalScroll(northWrap);
        formScroll.getViewport().setBackground(UIUtil.SURFACE);
        card.add(formScroll, BorderLayout.CENTER);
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

        JButton save = UIUtil.withIcon(UIUtil.successButton("Save Setting"), UIUtil.IconType.CHECK, 14, Color.WHITE);
        JButton clear = UIUtil.secondaryButton("Clear");

        save.addActionListener(e -> saveSetting());
        clear.addActionListener(e -> {
            keyField.setText("");
            valueField.setText("");
            table.clearSelection();
            constraintHintLabel.setText("Select a setting from the table to edit its value.");
        });

        buttons.add(save);
        buttons.add(clear);
        bar.add(buttons, BorderLayout.WEST);
        return bar;
    }

    private void configureTable() {
        table.setRowHeight(36);
        TableColumnModel cols = table.getColumnModel();
        cols.getColumn(0).setPreferredWidth(160);
        cols.getColumn(0).setCellRenderer(UIUtil.monoCellRenderer());

        cols.getColumn(1).setPreferredWidth(100);
        cols.getColumn(1).setCellRenderer(UIUtil.centeredCellRenderer());

        cols.getColumn(2).setPreferredWidth(220);
    }

    private void populateSelectedSetting() {
        int row = table.getSelectedRow();
        if (row < 0) {
            return;
        }
        String key = String.valueOf(tableModel.getValueAt(row, 0));
        String val = String.valueOf(tableModel.getValueAt(row, 1));
        keyField.setText(key);
        valueField.setText(val);
        constraintHintLabel.setText(switch (key) {
            case SystemSettingsService.KEY_TIMER_ENABLED -> "Accepted values: true or false";
            case SystemSettingsService.KEY_PASS_PERCENTAGE -> "Accepted range: 1 to 100 (percent)";
            case SystemSettingsService.KEY_DEFAULT_DURATION -> "Accepted range: 1 to 480 (minutes)";
            case SystemSettingsService.KEY_PLATFORM_NAME -> "Accepted value: non-empty display title";
            default -> "Enter the updated configuration value for " + key;
        });
    }

    private void saveSetting() {
        String key = keyField.getText().trim();
        String val = valueField.getText().trim();
        if (key.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Setting key cannot be empty.", "Input Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        try {
            settingsService.updateSetting(key, val);
            JOptionPane.showMessageDialog(this, "Setting '" + key + "' updated successfully.", "Success",
                    JOptionPane.INFORMATION_MESSAGE);
            refreshTable();
        } catch (DatabaseException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Save Failed",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    public void refreshTable() {
        try {
            tableModel.setRowCount(0);
            for (SystemSetting setting : settingsService.getAllSettings()) {
                tableModel.addRow(new Object[]{
                        setting.getKey(),
                        setting.getValue(),
                        setting.getDescription() == null ? "" : setting.getDescription()
                });
            }
        } catch (DatabaseException e) {
            JOptionPane.showMessageDialog(this, "Could not load settings:\n" + e.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
