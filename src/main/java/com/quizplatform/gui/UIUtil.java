package com.quizplatform.gui;

import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.text.JTextComponent;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dialog;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

/**
 * Central "Scholar Studio 2.0" design system and custom Graphics2D component library.
 *
 * Balances crisp editorial structure (rounded elevated surfaces, soft ambient shadow,
 * uppercase kickers, Consolas telemetry, role-distinct color identity) with bespoke
 * Graphics2D Swing primitives while preserving full FlatLaf 3.4.1 and Java 17 support.
 */
public final class UIUtil {

    // ---- Scholar Studio 2.0 Color System ----
    public static final Color PRIMARY = new Color(0x11, 0x19, 0x36);          // Deep Scholar Navy #111936
    public static final Color PRIMARY_DARK = new Color(0x0B, 0x11, 0x26);     // Deepest Brand Ink #0B1126
    public static final Color SECONDARY = new Color(0x1A, 0x25, 0x4B);        // Elevated Navy #1A254B
    public static final Color PRIMARY_LIGHT = SECONDARY;
    public static final Color PRIMARY_HOVER = new Color(0x23, 0x32, 0x64);    // Sidebar Hover Navy

    public static final Color ACCENT = new Color(0x25, 0x63, 0xEB);           // Primary Action Cobalt #2563EB
    public static final Color ACCENT_HOVER = new Color(0x1D, 0x4E, 0xD8);     // Cobalt Hover #1D4ED8
    public static final Color ACCENT_SOFT = new Color(0xEF, 0xF6, 0xFF);      // Participant Soft Tint #EFF6FF

    public static final Color ADMIN_INDIGO = new Color(0x4F, 0x46, 0xE5);     // Admin Royal Indigo #4F46E5
    public static final Color ADMIN_INDIGO_HOVER = new Color(0x43, 0x38, 0xCA);
    public static final Color ADMIN_SOFT = new Color(0xEE, 0xF2, 0xFF);       // Admin Soft Tint #EEF2FF

    public static final Color CREATOR_TEAL = new Color(0x0D, 0x94, 0x88);     // Creator Studio Teal #0D9488
    public static final Color CREATOR_TEAL_HOVER = new Color(0x0F, 0x76, 0x6E);
    public static final Color CREATOR_TEAL_LIGHT = new Color(0xF0, 0xFD, 0xFA); // #F0FDFA

    public static final Color PARTICIPANT_BLUE = ACCENT;
    public static final Color PARTICIPANT_SOFT = ACCENT_SOFT;

    public static final Color BACKGROUND = new Color(0xF3, 0xF5, 0xF9);       // Cool Alabaster #F3F5F9
    public static final Color SURFACE = Color.WHITE;                          // Elevated Card #FFFFFF
    public static final Color CARD = SURFACE;
    public static final Color SURFACE_ELEVATED = new Color(0xF8, 0xFA, 0xFC); // Soft Ice #F8FAFC

    public static final Color TEXT = new Color(0x0F, 0x17, 0x2A);             // Primary Ink #0F172A
    public static final Color TEXT_SECONDARY = new Color(0x47, 0x55, 0x69);   // Secondary Ink #475569
    public static final Color TEXT_MUTED = TEXT_SECONDARY;                    // Readable light-surface secondary ink
    public static final Color TEXT_SUBTLE = new Color(0x94, 0xA3, 0xB8);      // Muted Ink #94A3B8

    public static final Color BORDER = new Color(0xDC, 0xE2, 0xEE);           // Hairline Card Border #DCE2EE
    public static final Color BORDER_STRONG = new Color(0xCB, 0xD5, 0xE1);    // Emphasis Border #CBD5E1

    public static final Color SUCCESS = new Color(0x16, 0xA3, 0x4A);          // Approved / Correct / Pass #16A34A
    public static final Color SUCCESS_HOVER = new Color(0x15, 0x80, 0x3D);    // #15803D
    public static final Color SUCCESS_LIGHT = new Color(0xDC, 0xFC, 0xE7);    // #DCFCE7
    public static final Color SUCCESS_TEXT = new Color(0x14, 0x53, 0x2D);     // #14532D

    public static final Color WARNING = new Color(0xF5, 0x9E, 0x0B);          // Academic Marigold #F59E0B
    public static final Color WARNING_HOVER = new Color(0xD9, 0x77, 0x06);    // Pending Amber #D97706
    public static final Color WARNING_LIGHT = new Color(0xFE, 0xF3, 0xC7);    // Warm Pill #FEF3C7
    public static final Color WARNING_TEXT = new Color(0x78, 0x35, 0x0F);     // #78350F

    public static final Color DANGER = new Color(0xDC, 0x26, 0x26);           // Rejected / Wrong / Fail #DC2626
    public static final Color DANGER_HOVER = new Color(0xB9, 0x1C, 0x1C);     // #B91C1C
    public static final Color DANGER_LIGHT = new Color(0xFE, 0xE2, 0xE2);     // #FEE2E2
    public static final Color DANGER_TEXT = new Color(0x7F, 0x1D, 0x1D);      // #7F1D1D

    public static final Color INFO = new Color(0x02, 0x84, 0xC7);             // #0284C7
    public static final Color INFO_LIGHT = new Color(0xF0, 0xF9, 0xFF);       // #F0F9FF
    public static final Color INFO_TEXT = new Color(0x07, 0x59, 0x85);        // #075985

    public static final Color HOVER_ROW = new Color(0xF1, 0xF5, 0xF9);        // Table hover row tint
    public static final Color SELECTED_ROW = new Color(0xDB, 0xEA, 0xFE);     // Table selected row tint
    public static final Color ZEBRA_ROW = new Color(0xFA, 0xFB, 0xFD);        // Subtle alternating row

    // ---- Layout & Spacing Scale (4px base) ----
    public static final int SIDEBAR_WIDTH = 230;
    public static final int HEADER_HEIGHT = 64;
    public static final int STATUS_BAR_HEIGHT = 34;

    public static final int SPACE_XS = 4;
    public static final int SPACE_SM = 8;
    public static final int SPACE_MD = 12;
    public static final int SPACE_LG = 16;
    public static final int SPACE_XL = 20;
    public static final int SPACE_2XL = 24;

    public static final int INPUT_HEIGHT = 40;
    public static final int BUTTON_HEIGHT = 38;
    public static final int COMPACT_BUTTON_HEIGHT = 32;

    private static final String UI_FONT_FAMILY = "Segoe UI";
    private static final String MONO_FONT_FAMILY = "Consolas";

    private static boolean themeInitialized = false;

    private UIUtil() {
    }

    /** Vector icon types painted cleanly via Graphics2D without OS emoji variance. */
    public enum IconType {
        DASHBOARD,
        QUIZ,
        USERS,
        APPROVAL,
        SETTINGS,
        REPORTS,
        CREATE,
        QUESTIONS,
        FEEDBACK,
        HISTORY,
        ANALYTICS,
        PROFILE,
        LOGOUT,
        SEARCH,
        REFRESH,
        CHECK,
        CLOSE,
        TIMER,
        EMPTY,
        DATABASE,
        EYE,
        LOCK,
        MORTARBOARD,
        ARROW_RIGHT,
        FLAG,
        SPARK
    }

    /** Accent bar edge placement for {@link RoundedCardPanel}. */
    public enum AccentPosition {
        NONE,
        TOP,
        LEFT
    }

    /**
     * Initializes FlatLaf Light Look and Feel with Scholar Studio 2.0 tokens.
     * Safe to call multiple times (executes once).
     */
    public static synchronized void setupTheme() {
        if (themeInitialized) {
            return;
        }
        try {
            UIManager.put("ClassLoader", UIUtil.class.getClassLoader());
            FlatLightLaf.setup();

            UIManager.put("defaultFont", normalFont());
            UIManager.put("Button.arc", 10);
            UIManager.put("Button.disabledText", TEXT_SECONDARY);
            UIManager.put("Button.disabledBackground", SURFACE_ELEVATED);
            UIManager.put("Component.arc", 10);
            UIManager.put("TextComponent.arc", 10);
            UIManager.put("ProgressBar.arc", 999);
            UIManager.put("Component.focusWidth", 2);
            UIManager.put("Component.focusColor", ACCENT);
            UIManager.put("Component.borderColor", BORDER);
            UIManager.put("Component.focusedBorderColor", ACCENT);
            UIManager.put("TextField.background", SURFACE);
            UIManager.put("PasswordField.background", SURFACE);
            UIManager.put("ComboBox.background", SURFACE);
            UIManager.put("Table.showHorizontalLines", false);
            UIManager.put("Table.showVerticalLines", false);
            UIManager.put("Table.rowHeight", 40);
            UIManager.put("Table.intercellSpacing", new Dimension(0, 0));
            UIManager.put("Table.gridColor", BORDER);
            UIManager.put("Table.selectionBackground", SELECTED_ROW);
            UIManager.put("Table.selectionForeground", TEXT);
            UIManager.put("TableHeader.bottomSeparatorColor", BORDER);
            UIManager.put("ScrollBar.thumbArc", 999);
            UIManager.put("ScrollBar.width", 8);
            UIManager.put("TabbedPane.selectedBackground", SURFACE);
            UIManager.put("TabbedPane.underlineColor", ACCENT);
            themeInitialized = true;
        } catch (Exception e) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }
        }
    }

    // ---- Typography ----
    public static Font heroFont() {
        return new Font(UI_FONT_FAMILY, Font.BOLD, 26);
    }

    public static Font kpiFont() {
        return new Font(UI_FONT_FAMILY, Font.BOLD, 28);
    }

    public static Font titleFont() {
        return new Font(UI_FONT_FAMILY, Font.BOLD, 22);
    }

    public static Font subTitleFont() {
        return new Font(UI_FONT_FAMILY, Font.BOLD, 17);
    }

    public static Font headingFont() {
        return new Font(UI_FONT_FAMILY, Font.BOLD, 15);
    }

    public static Font normalFont() {
        return new Font(UI_FONT_FAMILY, Font.PLAIN, 13);
    }

    public static Font boldFont() {
        return new Font(UI_FONT_FAMILY, Font.BOLD, 13);
    }

    public static Font labelFont() {
        return new Font(UI_FONT_FAMILY, Font.BOLD, 13);
    }

    public static Font smallFont() {
        return new Font(UI_FONT_FAMILY, Font.PLAIN, 12);
    }

    public static Font smallBoldFont() {
        return new Font(UI_FONT_FAMILY, Font.BOLD, 12);
    }

    public static Font kickerFont() {
        return new Font(UI_FONT_FAMILY, Font.BOLD, 10);
    }

    public static Font monoFont() {
        return new Font(MONO_FONT_FAMILY, Font.PLAIN, 13);
    }

    public static Font monoBoldFont() {
        return new Font(MONO_FONT_FAMILY, Font.BOLD, 20);
    }

    // ---- Spacing Helpers ----
    public static Border pagePadding() {
        return BorderFactory.createEmptyBorder(SPACE_XL, SPACE_2XL, SPACE_XL, SPACE_2XL);
    }

    public static Border cardPadding() {
        return BorderFactory.createEmptyBorder(SPACE_LG, SPACE_XL, SPACE_LG, SPACE_XL);
    }

    public static Component verticalGap(int pixels) {
        return Box.createVerticalStrut(pixels);
    }

    // ---- Labels ----
    public static JLabel title(String text) {
        JLabel label = new JLabel(text);
        label.setFont(titleFont());
        label.setForeground(TEXT);
        return label;
    }

    public static JLabel heading(String text) {
        JLabel label = new JLabel(text);
        label.setFont(headingFont());
        label.setForeground(TEXT);
        return label;
    }

    public static JLabel fieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(labelFont());
        label.setForeground(TEXT);
        return label;
    }

    public static JLabel kickerLabel(String text, Color color) {
        JLabel label = new JLabel(text != null ? text.toUpperCase() : "");
        label.setFont(kickerFont());
        label.setForeground(color != null ? color : TEXT_SECONDARY);
        return label;
    }

    public static JLabel mutedLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(smallFont());
        label.setForeground(TEXT_SECONDARY);
        return label;
    }

    // ---- Section Header Factories ----
    public static JPanel sectionHeader(String title, String subtitle) {
        return sectionHeader(title, subtitle, null);
    }

    public static JPanel sectionHeader(String title, String subtitle, JComponent rightAccessory) {
        return buildHeaderPanel(null, title, subtitle, rightAccessory);
    }

    /** Editorial numbered section header ("01" marigold pill + title + subtle hairline divider). */
    public static JPanel numberedSectionHeader(String stepNumber, String title, String subtitle,
                                               JComponent rightAccessory) {
        return buildHeaderPanel(stepNumber, title, subtitle, rightAccessory);
    }

    private static JPanel buildHeaderPanel(String stepNumber, String title, String subtitle,
                                           JComponent rightAccessory) {
        JPanel header = new JPanel(new BorderLayout(SPACE_MD, 0));
        header.setOpaque(false);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER),
                BorderFactory.createEmptyBorder(0, 0, SPACE_MD, 0)));

        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.X_AXIS));
        left.setOpaque(false);

        if (stepNumber != null && !stepNumber.isBlank()) {
            JLabel numBadge = badge(stepNumber, WARNING_LIGHT, WARNING_TEXT);
            numBadge.setFont(smallBoldFont());
            numBadge.setAlignmentY(Component.CENTER_ALIGNMENT);
            left.add(numBadge);
            left.add(Box.createHorizontalStrut(SPACE_SM));
        }

        JPanel titles = new JPanel();
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.setOpaque(false);
        titles.setAlignmentY(Component.CENTER_ALIGNMENT);

        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(subTitleFont());
        titleLabel.setForeground(TEXT);
        titleLabel.setMinimumSize(new Dimension(0, 20));
        titleLabel.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));
        titles.add(titleLabel);

        if (subtitle != null && !subtitle.isBlank()) {
            titles.add(Box.createVerticalStrut(2));
            JLabel subLbl = mutedLabel(subtitle);
            subLbl.setMinimumSize(new Dimension(0, 16));
            subLbl.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 12));
            titles.add(subLbl);
        }

        left.setMinimumSize(new Dimension(0, 0));
        left.add(titles);
        header.add(left, BorderLayout.CENTER);

        if (rightAccessory != null) {
            JPanel rightWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            rightWrap.setOpaque(false);
            rightWrap.add(rightAccessory);
            header.add(rightWrap, BorderLayout.EAST);
        }

        return header;
    }

    // ---- Buttons with Natural FlatLaf Measurement & Arc=10 Styling ----
    public static JButton primaryButton(String text) {
        return styledButton(text, ACCENT, ACCENT_HOVER, ACCENT_HOVER, Color.WHITE, BUTTON_HEIGHT);
    }

    public static JButton indigoButton(String text) {
        return styledButton(text, ADMIN_INDIGO, ADMIN_INDIGO_HOVER, ADMIN_INDIGO_HOVER, Color.WHITE, BUTTON_HEIGHT);
    }

    public static JButton dangerButton(String text) {
        return styledButton(text, DANGER, DANGER_HOVER, DANGER_HOVER, Color.WHITE, BUTTON_HEIGHT);
    }

    public static JButton successButton(String text) {
        return styledButton(text, SUCCESS, SUCCESS_HOVER, SUCCESS_HOVER, Color.WHITE, BUTTON_HEIGHT);
    }

    public static JButton warningButton(String text) {
        return styledButton(text, WARNING, WARNING_HOVER, WARNING_HOVER, WARNING_TEXT, BUTTON_HEIGHT);
    }

    public static JButton neutralButton(String text) {
        return styledButton(text, TEXT_SECONDARY, PRIMARY, PRIMARY, Color.WHITE, BUTTON_HEIGHT);
    }

    public static JButton tealButton(String text) {
        return styledButton(text, CREATOR_TEAL, CREATOR_TEAL_HOVER, CREATOR_TEAL_HOVER, Color.WHITE, BUTTON_HEIGHT);
    }

    public static JButton withIcon(JButton button, IconType iconType, int size, Color iconColor) {
        int targetHeight = button.getPreferredSize() != null && button.getPreferredSize().height > 0
                ? button.getPreferredSize().height
                : BUTTON_HEIGHT;
        button.setIcon(vectorIcon(iconType, size, iconColor));
        button.setDisabledIcon(vectorIcon(iconType, size, TEXT_SUBTLE));
        button.setIconTextGap(8);
        button.setPreferredSize(null);
        Dimension natural = button.getPreferredSize();
        Dimension adjusted = new Dimension(Math.max(96, natural.width + 8), Math.max(targetHeight, natural.height));
        button.setPreferredSize(adjusted);
        button.setMinimumSize(adjusted);
        return button;
    }

    public static JButton compactPrimaryButton(String text) {
        return styledButton(text, ACCENT, ACCENT_HOVER, ACCENT_HOVER, Color.WHITE, COMPACT_BUTTON_HEIGHT);
    }

    public static JButton secondaryButton(String text) {
        return secondaryButton(text, BUTTON_HEIGHT);
    }

    public static JButton compactSecondaryButton(String text) {
        return secondaryButton(text, COMPACT_BUTTON_HEIGHT);
    }

    private static JButton secondaryButton(String text, int height) {
        JButton btn = new JButton(text);
        btn.setFont(labelFont());
        btn.setBackground(SURFACE);
        btn.setForeground(TEXT);
        btn.setFocusPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.putClientProperty("FlatLaf.style",
                "arc: 10; borderWidth: 1; borderColor: #CBD5E1; hoverBorderColor: #94A3B8; "
                        + "background: #FFFFFF; hoverBackground: #F1F5F9; pressedBackground: #E2E8F0; "
                        + "foreground: #0F172A; disabledBackground: #F8FAFC; disabledBorderColor: #DCE2EE; "
                        + "disabledText: #94A3B8; margin: 6,14,6,14");
        applyMeasuredButtonSize(btn, text, height, 88);
        return btn;
    }

    private static JButton styledButton(String text, Color background, Color hoverColor,
                                        Color borderColor, Color textColor, int height) {
        JButton button = new JButton(text);
        button.setFont(labelFont());
        button.setBackground(background);
        button.setForeground(textColor);
        button.setFocusPainted(false);
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        button.putClientProperty("FlatLaf.style",
                "arc: 10; borderWidth: 1; borderColor: " + toHex(borderColor) + "; "
                        + "background: " + toHex(background) + "; "
                        + "hoverBackground: " + toHex(hoverColor) + "; "
                        + "pressedBackground: " + toHex(borderColor) + "; "
                        + "foreground: " + toHex(textColor) + "; "
                        + "disabledBackground: #F8FAFC; disabledBorderColor: #DCE2EE; "
                        + "disabledText: #94A3B8; margin: 6,16,6,16");
        applyMeasuredButtonSize(button, text, height, 96);
        return button;
    }

    private static String toHex(Color c) {
        return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    /** Measures natural FlatLaf button width + margins while locking exact target height. */
    private static void applyMeasuredButtonSize(JButton button, String text, int height, int minWidth) {
        button.setPreferredSize(null);
        Dimension natural = button.getPreferredSize();
        FontMetrics fm = button.getFontMetrics(button.getFont());
        int textWidth = text == null ? 0 : fm.stringWidth(text);
        int width = Math.max(minWidth, Math.max(natural.width + 6, textWidth + 44));
        Dimension sized = new Dimension(width, height);
        button.setPreferredSize(sized);
        button.setMinimumSize(sized);
    }

    // ---- Inputs & Dropdowns ----
    public static void styleField(JTextComponent field) {
        if (field == null) {
            return;
        }
        field.setFont(normalFont());
        field.setForeground(TEXT);
        field.setBackground(field.isEditable() ? SURFACE : SURFACE_ELEVATED);
        Dimension pref = field.getPreferredSize();
        if (pref != null && pref.height < INPUT_HEIGHT) {
            field.setPreferredSize(new Dimension(Math.max(pref.width, 160), INPUT_HEIGHT));
        }
    }

    public static void styleCombo(JComboBox<?> combo) {
        if (combo == null) {
            return;
        }
        combo.setFont(normalFont());
        combo.setForeground(TEXT);
        combo.setBackground(SURFACE);
        Dimension pref = combo.getPreferredSize();
        if (pref != null && pref.height < INPUT_HEIGHT) {
            combo.setPreferredSize(new Dimension(Math.max(pref.width, 160), INPUT_HEIGHT));
        }
    }

    public static void styleTextArea(JTextArea area) {
        if (area == null) {
            return;
        }
        area.setFont(normalFont());
        area.setForeground(TEXT);
        area.setBackground(area.isEditable() ? SURFACE : SURFACE_ELEVATED);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setBorder(BorderFactory.createEmptyBorder(SPACE_SM, SPACE_MD, SPACE_SM, SPACE_MD));
    }

    /** Pairs a password field with a crisp Scholar Studio Show/Hide visibility toggle. */
    public static JPanel passwordFieldWithToggle(JPasswordField field) {
        styleField(field);
        char defaultEcho = field.getEchoChar();

        JToggleButton toggle = new JToggleButton("Show");
        toggle.setFont(smallBoldFont());
        toggle.setForeground(TEXT_SECONDARY);
        toggle.setBackground(SURFACE);
        toggle.setIcon(vectorIcon(IconType.EYE, 14, TEXT_SECONDARY));
        toggle.setIconTextGap(5);
        toggle.setFocusPainted(false);
        toggle.setCursor(new Cursor(Cursor.HAND_CURSOR));
        toggle.putClientProperty("FlatLaf.style",
                "arc: 10; borderWidth: 1; borderColor: #CBD5E1; background: #FFFFFF; "
                        + "hoverBackground: #F1F5F9; margin: 4,10,4,10");
        int height = field.getPreferredSize() != null && field.getPreferredSize().height > 0
                ? field.getPreferredSize().height : INPUT_HEIGHT;
        toggle.setPreferredSize(new Dimension(82, height));
        toggle.setMinimumSize(new Dimension(82, height));
        toggle.setToolTipText("Toggle password visibility");

        toggle.addActionListener(e -> {
            if (toggle.isSelected()) {
                field.setEchoChar((char) 0);
                toggle.setText("Hide");
                toggle.setForeground(ACCENT);
                toggle.setIcon(vectorIcon(IconType.EYE, 14, ACCENT));
                toggle.setBackground(ACCENT_SOFT);
            } else {
                field.setEchoChar(defaultEcho);
                toggle.setText("Show");
                toggle.setForeground(TEXT_SECONDARY);
                toggle.setIcon(vectorIcon(IconType.EYE, 14, TEXT_SECONDARY));
                toggle.setBackground(SURFACE);
            }
        });

        JPanel row = new JPanel(new BorderLayout(SPACE_SM, 0));
        row.setOpaque(false);
        row.add(field, BorderLayout.CENTER);
        row.add(toggle, BorderLayout.EAST);
        return row;
    }

    /** Scrollable container that tracks JScrollPane viewport width without horizontal overflow. */
    public static class ViewportWidthPanel extends JPanel implements Scrollable {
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

    // ---- Custom Graphics2D Primitives (Scholar Studio 2.0) ----

    /**
     * Rounded elevated container card (arc=14, 1px #DCE2EE border, soft ambient drop shadow,
     * optional 4px top or left accent bar clipped smoothly inside the card silhouette).
     */
    public static class RoundedCardPanel extends JPanel {
        private int arc = 14;
        private Color cardBackground = SURFACE;
        private Color borderColor = BORDER;
        private Color accentColor;
        private AccentPosition accentPosition = AccentPosition.NONE;

        public RoundedCardPanel() {
            this(new BorderLayout());
        }

        public RoundedCardPanel(java.awt.LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        public void setArc(int arc) {
            this.arc = arc;
            repaint();
        }

        public void setCardBackground(Color color) {
            this.cardBackground = color != null ? color : SURFACE;
            repaint();
        }

        public void setBorderColor(Color color) {
            this.borderColor = color != null ? color : BORDER;
            repaint();
        }

        public void setAccent(Color color, AccentPosition position) {
            this.accentColor = color;
            this.accentPosition = position != null ? position : AccentPosition.NONE;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                if (w <= 4 || h <= 4) {
                    return;
                }

                // Soft ambient shadow (2px bottom / 1px side diffusion)
                g2.setColor(new Color(15, 23, 42, 10));
                g2.fill(new RoundRectangle2D.Float(1, 2, w - 2, h - 2, arc, arc));
                g2.setColor(new Color(15, 23, 42, 6));
                g2.fill(new RoundRectangle2D.Float(0, 3, w, h - 3, arc + 1, arc + 1));

                RoundRectangle2D.Float cardShape = new RoundRectangle2D.Float(0.5f, 0.5f, w - 2f, h - 3f, arc, arc);
                g2.setColor(cardBackground);
                g2.fill(cardShape);

                if (accentColor != null && accentPosition != AccentPosition.NONE) {
                    Shape oldClip = g2.getClip();
                    Area clipArea = new Area(cardShape);
                    if (oldClip != null) {
                        clipArea.intersect(new Area(oldClip));
                    }
                    g2.setClip(clipArea);
                    g2.setColor(accentColor);
                    if (accentPosition == AccentPosition.TOP) {
                        g2.fill(new Rectangle2D.Float(0, 0, w, 4));
                    } else if (accentPosition == AccentPosition.LEFT) {
                        g2.fill(new Rectangle2D.Float(0, 0, 4, h));
                    }
                    g2.setClip(oldClip);
                }

                g2.setColor(borderColor);
                g2.setStroke(new BasicStroke(1f));
                g2.draw(cardShape);
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    /**
     * Full-width interactive MCQ answer card (minHeight >= 52, arc=12) wrapping a real JRadioButton
     * so ButtonGroup state and clientProperty("optionId") remain 100% compatible with tests.
     */
    public static class OptionCardButton extends JPanel {
        public enum ReviewState { NONE, CORRECT, INCORRECT }

        private final JRadioButton radio;
        private final String letter;
        private final JTextArea textArea;
        private boolean hovered = false;
        private ReviewState reviewState = ReviewState.NONE;

        public OptionCardButton(String letter, String text, long optionId, boolean selected) {
            this.letter = letter != null ? letter : "?";
            setLayout(new BorderLayout(SPACE_MD, 0));
            setOpaque(false);
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

            this.radio = new JRadioButton();
            radio.setOpaque(false);
            radio.setFocusPainted(false);
            radio.putClientProperty("optionId", optionId);
            radio.setSelected(selected);
            // Compact accessible control paired with painted circular letter badge
            radio.setPreferredSize(new Dimension(18, 18));

            JPanel badgeSpacer = new JPanel(new GridBagLayout()) {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    Graphics2D g2 = (Graphics2D) g.create();
                    try {
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        int size = 30;
                        int cx = 32;
                        int cy = Math.max(0, (getHeight() - size) / 2);
                        Color circleFill = PRIMARY;
                        Color letterInk = Color.WHITE;
                        if (reviewState == ReviewState.CORRECT) {
                            circleFill = SUCCESS;
                        } else if (reviewState == ReviewState.INCORRECT) {
                            circleFill = DANGER;
                        } else if (radio.isSelected()) {
                            circleFill = ACCENT;
                        } else if (hovered) {
                            circleFill = SECONDARY;
                        }
                        g2.setColor(circleFill);
                        g2.fill(new Ellipse2D.Float(cx, cy, size, size));

                        g2.setColor(letterInk);
                        g2.setFont(labelFont());
                        FontMetrics fm = g2.getFontMetrics();
                        int tx = cx + (size - fm.stringWidth(OptionCardButton.this.letter)) / 2;
                        int ty = cy + ((size - fm.getHeight()) / 2) + fm.getAscent();
                        g2.drawString(OptionCardButton.this.letter, tx, ty);
                    } finally {
                        g2.dispose();
                    }
                }
            };
            badgeSpacer.setOpaque(false);
            badgeSpacer.setPreferredSize(new Dimension(64, 34));
            GridBagConstraints radioGbc = new GridBagConstraints();
            radioGbc.gridx = 0;
            radioGbc.gridy = 0;
            radioGbc.anchor = GridBagConstraints.WEST;
            radioGbc.insets = new Insets(0, 4, 0, 42);
            badgeSpacer.add(radio, radioGbc);

            this.textArea = new JTextArea(text != null ? text : "") {
                @Override
                public Dimension getPreferredSize() {
                    int targetW = getWidth() > 40 ? getWidth() : 240;
                    if (getSize().width != targetW) {
                        setSize(new Dimension(targetW, Short.MAX_VALUE));
                    }
                    Dimension pref = super.getPreferredSize();
                    return new Dimension(Math.min(pref.width, targetW), pref.height);
                }
            };
            textArea.setFont(new Font(UI_FONT_FAMILY, selected ? Font.BOLD : Font.PLAIN, 14));
            textArea.setForeground(TEXT);
            textArea.setOpaque(false);
            textArea.setLineWrap(true);
            textArea.setWrapStyleWord(true);
            textArea.setEditable(false);
            textArea.setFocusable(false);
            textArea.setBorder(BorderFactory.createEmptyBorder(7, 0, 5, 0));
            textArea.setCursor(new Cursor(Cursor.HAND_CURSOR));

            add(badgeSpacer, BorderLayout.WEST);
            add(textArea, BorderLayout.CENTER);
        }

        public JRadioButton getRadioButton() {
            return radio;
        }

        public JTextArea getTextArea() {
            return textArea;
        }

        public void setReviewState(ReviewState state) {
            this.reviewState = state != null ? state : ReviewState.NONE;
            refreshVisualState();
        }

        public void setHovered(boolean hovered) {
            this.hovered = hovered;
            repaint();
        }

        public void refreshVisualState() {
            boolean sel = radio.isSelected();
            textArea.setFont(new Font(UI_FONT_FAMILY, sel ? Font.BOLD : Font.PLAIN, 14));
            if (reviewState == ReviewState.CORRECT) {
                textArea.setForeground(SUCCESS_TEXT);
            } else if (reviewState == ReviewState.INCORRECT) {
                textArea.setForeground(DANGER_TEXT);
            } else {
                textArea.setForeground(sel ? PRIMARY : TEXT);
            }
            repaint();
        }

        @Override
        public Dimension getMinimumSize() {
            Dimension d = super.getMinimumSize();
            return new Dimension(d.width, Math.max(54, d.height));
        }

        @Override
        public Dimension getPreferredSize() {
            Dimension d = super.getPreferredSize();
            return new Dimension(d.width, Math.max(54, d.height));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                boolean sel = radio.isSelected();

                Color bg = SURFACE;
                Color border = BORDER;
                float stroke = 1.2f;

                if (reviewState == ReviewState.CORRECT) {
                    bg = SUCCESS_LIGHT;
                    border = SUCCESS;
                    stroke = 1.8f;
                } else if (reviewState == ReviewState.INCORRECT) {
                    bg = DANGER_LIGHT;
                    border = DANGER;
                    stroke = 1.8f;
                } else if (sel) {
                    bg = ACCENT_SOFT;
                    border = ACCENT;
                    stroke = 2.0f;
                } else if (hovered) {
                    bg = SURFACE_ELEVATED;
                    border = ACCENT;
                    stroke = 1.5f;
                }

                RoundRectangle2D.Float shape = new RoundRectangle2D.Float(1, 1, w - 2f, h - 2f, 12, 12);
                g2.setColor(bg);
                g2.fill(shape);
                g2.setColor(border);
                g2.setStroke(new BasicStroke(stroke));
                g2.draw(shape);
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    /**
     * Square 36x36 rounded tile (arc=8) for Question Navigator palettes with crisp 5-state rendering.
     */
    public static class QuestionNavTile extends JButton {
        public enum TileState { CURRENT, ANSWERED, UNANSWERED, CORRECT, WRONG }

        private TileState tileState = TileState.UNANSWERED;

        public QuestionNavTile(int number) {
            super(String.valueOf(number));
            setFont(smallBoldFont());
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            Dimension dim = new Dimension(38, 36);
            setPreferredSize(dim);
            setMinimumSize(dim);
            setMargin(new Insets(0, 0, 0, 0));
        }

        public void setTileState(TileState state) {
            this.tileState = state != null ? state : TileState.UNANSWERED;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();

                Color fill = SURFACE;
                Color border = BORDER_STRONG;
                Color ink = TEXT_SECONDARY;
                float stroke = 1.2f;

                switch (tileState) {
                    case CURRENT -> {
                        fill = PRIMARY;
                        border = ACCENT;
                        ink = Color.WHITE;
                        stroke = 2.0f;
                    }
                    case ANSWERED -> {
                        fill = ACCENT;
                        border = ACCENT_HOVER;
                        ink = Color.WHITE;
                    }
                    case CORRECT -> {
                        fill = SUCCESS;
                        border = SUCCESS_HOVER;
                        ink = Color.WHITE;
                    }
                    case WRONG -> {
                        fill = DANGER;
                        border = DANGER_HOVER;
                        ink = Color.WHITE;
                    }
                    case UNANSWERED -> {
                        fill = getModel().isRollover() ? ACCENT_SOFT : SURFACE;
                        border = getModel().isRollover() ? ACCENT : BORDER_STRONG;
                        ink = TEXT_SECONDARY;
                    }
                }

                RoundRectangle2D.Float rect = new RoundRectangle2D.Float(1, 1, w - 2.5f, h - 2.5f, 8, 8);
                g2.setColor(fill);
                g2.fill(rect);
                g2.setColor(border);
                g2.setStroke(new BasicStroke(stroke));
                g2.draw(rect);

                g2.setFont(getFont());
                g2.setColor(ink);
                FontMetrics fm = g2.getFontMetrics();
                String txt = getText();
                int tx = (w - fm.stringWidth(txt)) / 2;
                int ty = ((h - fm.getHeight()) / 2) + fm.getAscent();
                g2.drawString(txt, tx, ty);
            } finally {
                g2.dispose();
            }
        }
    }

    /**
     * Editorial KPI metric card featuring uppercase kicker, 28pt bold value label,
     * subtitle readout, and right-aligned tinted vector icon badge.
     */
    public static class KpiStatCard extends RoundedCardPanel {
        public KpiStatCard(String caption, JLabel valueLabel, String subtitle, Color accentColor, IconType iconType) {
            super(new BorderLayout(SPACE_SM, SPACE_XS));
            Color stripe = accentColor != null ? accentColor : ACCENT;
            setAccent(stripe, AccentPosition.TOP);
            setBorder(BorderFactory.createEmptyBorder(SPACE_MD + 2, SPACE_LG, SPACE_MD, SPACE_LG));

            JPanel top = new JPanel(new BorderLayout(SPACE_SM, 0));
            top.setOpaque(false);
            JLabel captionLabel = kickerLabel(caption, TEXT_SECONDARY);
            top.add(captionLabel, BorderLayout.WEST);

            if (iconType != null) {
                JLabel iconBadge = new JLabel(vectorIcon(iconType, 14, stripe)) {
                    @Override
                    protected void paintComponent(Graphics g) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        g2.setColor(softTintFor(stripe));
                        g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 8, 8));
                        g2.dispose();
                        super.paintComponent(g);
                    }
                };
                iconBadge.setHorizontalAlignment(SwingConstants.CENTER);
                iconBadge.setPreferredSize(new Dimension(28, 28));
                top.add(iconBadge, BorderLayout.EAST);
            }
            add(top, BorderLayout.NORTH);

            valueLabel.setFont(kpiFont());
            valueLabel.setForeground(TEXT);
            valueLabel.setHorizontalAlignment(SwingConstants.LEFT);
            add(valueLabel, BorderLayout.CENTER);

            if (subtitle != null && !subtitle.isBlank()) {
                JLabel subLabel = mutedLabel(subtitle);
                add(subLabel, BorderLayout.SOUTH);
            }
        }
    }

    /** Crisp capsule pill badge (arc=999) for workflow statuses, pass/fail standing, and roles. */
    public static class StatusPillLabel extends JLabel {
        private final Color bgColor;
        private final Color fgColor;

        public StatusPillLabel(String text, Color bgColor, Color fgColor) {
            super("  " + (text != null ? text : "") + "  ", SwingConstants.CENTER);
            this.bgColor = bgColor != null ? bgColor : SURFACE_ELEVATED;
            this.fgColor = fgColor != null ? fgColor : TEXT_SECONDARY;
            setFont(smallBoldFont());
            setForeground(this.fgColor);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                g2.setColor(bgColor);
                g2.fill(new RoundRectangle2D.Float(0, 0, w, h, h, h));
            } finally {
                g2.dispose();
            }
            super.paintComponent(g);
        }
    }

    private static Color softTintFor(Color base) {
        if (ADMIN_INDIGO.equals(base)) return ADMIN_SOFT;
        if (CREATOR_TEAL.equals(base)) return CREATOR_TEAL_LIGHT;
        if (SUCCESS.equals(base)) return SUCCESS_LIGHT;
        if (WARNING.equals(base) || WARNING_HOVER.equals(base)) return WARNING_LIGHT;
        if (DANGER.equals(base)) return DANGER_LIGHT;
        if (PRIMARY.equals(base) || SECONDARY.equals(base)) return new Color(0xEA, 0xEE, 0xF8);
        return ACCENT_SOFT;
    }

    /** Creates an editorial rounded header surface with a 4px left role/section accent bar. */
    public static JPanel sectionSurface(String stepNumber, String title, String subtitle,
                                        Color leftAccentColor, JComponent rightAccessory) {
        RoundedCardPanel surface = new RoundedCardPanel(new BorderLayout());
        surface.setAccent(leftAccentColor != null ? leftAccentColor : PRIMARY, AccentPosition.LEFT);
        surface.setBorder(BorderFactory.createEmptyBorder(SPACE_MD, SPACE_XL, SPACE_MD, SPACE_XL));
        surface.add(buildHeaderPanel(stepNumber, title, subtitle, rightAccessory), BorderLayout.CENTER);
        return surface;
    }

    /** Scrollbar-clean vertical scroll pane without double borders. */
    public static JScrollPane verticalScroll(JComponent content) {
        JScrollPane scroll = new JScrollPane(content,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(BACKGROUND);
        return scroll;
    }

    // ---- Surfaces & Cards ----
    /** Standard elevated rounded card surface. */
    public static JPanel card(String title, JComponent content) {
        RoundedCardPanel wrapper = new RoundedCardPanel(new BorderLayout(0, SPACE_MD));
        wrapper.setBorder(cardPadding());
        if (title != null && !title.isBlank()) {
            JLabel header = heading(title);
            header.setBorder(BorderFactory.createEmptyBorder(0, 0, SPACE_XS, 0));
            wrapper.add(header, BorderLayout.NORTH);
        }
        wrapper.add(content, BorderLayout.CENTER);
        return wrapper;
    }

    /** Subtle elevated container section for secondary reference panels. */
    public static JPanel flatSection(String title, JComponent content) {
        RoundedCardPanel section = new RoundedCardPanel(new BorderLayout(0, SPACE_SM));
        section.setCardBackground(SURFACE_ELEVATED);
        section.setBorder(BorderFactory.createEmptyBorder(SPACE_MD, SPACE_LG, SPACE_MD, SPACE_LG));
        if (title != null && !title.isBlank()) {
            section.add(heading(title), BorderLayout.NORTH);
        }
        section.add(content, BorderLayout.CENTER);
        return section;
    }

    /** Crisp bordered rounded surface with optional top accent stripe. */
    public static JPanel borderedSurface(JComponent content, Color topAccentColor) {
        RoundedCardPanel panel = new RoundedCardPanel(new BorderLayout());
        if (topAccentColor != null) {
            panel.setAccent(topAccentColor, AccentPosition.TOP);
        }
        panel.setBorder(cardPadding());
        panel.add(content, BorderLayout.CENTER);
        return panel;
    }

    // ---- KPI Metric Card Factory ----
    public static JPanel metricCard(String caption, JLabel valueLabel, String subtitle, Color accentColor) {
        return new KpiStatCard(caption, valueLabel, subtitle, accentColor, null);
    }

    public static JPanel metricCard(String caption, JLabel valueLabel, String subtitle,
                                    Color accentColor, IconType iconType) {
        return new KpiStatCard(caption, valueLabel, subtitle, accentColor, iconType);
    }

    // ---- Empty State Panel ----
    public static JPanel emptyState(String title, String subtitle) {
        return emptyState(vectorIcon(IconType.EMPTY, 32, TEXT_SUBTLE), title, subtitle);
    }

    public static JPanel emptyState(Icon icon, String title, String subtitle) {
        RoundedCardPanel wrapper = new RoundedCardPanel(new BorderLayout());
        wrapper.setCardBackground(SURFACE_ELEVATED);
        wrapper.setBorder(BorderFactory.createEmptyBorder(SPACE_2XL, SPACE_2XL, SPACE_2XL, SPACE_2XL));

        JPanel stack = new JPanel();
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));
        stack.setOpaque(false);

        if (icon != null) {
            JLabel iconLabel = new JLabel(icon, SwingConstants.CENTER);
            iconLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
            stack.add(iconLabel);
            stack.add(Box.createVerticalStrut(SPACE_MD));
        }

        JLabel titleLbl = new JLabel(title, SwingConstants.CENTER);
        titleLbl.setFont(headingFont());
        titleLbl.setForeground(TEXT);
        titleLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
        stack.add(titleLbl);

        if (subtitle != null && !subtitle.isBlank()) {
            stack.add(Box.createVerticalStrut(SPACE_XS));
            JLabel subLbl = new JLabel(subtitle, SwingConstants.CENTER);
            subLbl.setFont(smallFont());
            subLbl.setForeground(TEXT_SECONDARY);
            subLbl.setAlignmentX(Component.CENTER_ALIGNMENT);
            stack.add(subLbl);
        }

        wrapper.add(stack, BorderLayout.CENTER);
        return wrapper;
    }

    // ---- Status Badges & Shared Table Renderers ----
    public static JLabel statusBadge(String status) {
        String labelText = status != null ? status : "UNKNOWN";
        Color bg = SURFACE_ELEVATED;
        Color fg = TEXT_SECONDARY;

        String upper = labelText.toUpperCase();
        if (upper.contains("APPROVED") || upper.contains("COMPLETED")
                || upper.contains("PASS") || upper.contains("CORRECT")
                || upper.contains("ACTIVE") || upper.contains("CONNECTED")) {
            bg = SUCCESS_LIGHT;
            fg = SUCCESS_TEXT;
        } else if (upper.contains("PUBLISHED") || upper.contains("QUIZ CREATOR")
                || upper.contains("QUIZ_CREATOR") || upper.contains("INFO")) {
            bg = CREATOR_TEAL_LIGHT;
            fg = new Color(0x11, 0x5E, 0x59);
        } else if (upper.contains("PENDING") || upper.contains("WARNING") || upper.contains("SKIPPED")) {
            bg = WARNING_LIGHT;
            fg = WARNING_TEXT;
        } else if (upper.contains("REJECTED") || upper.contains("FAIL")
                || upper.contains("AUTO_SUBMITTED") || upper.contains("WRONG")
                || upper.contains("DISCONNECTED")) {
            bg = DANGER_LIGHT;
            fg = DANGER_TEXT;
        } else if (upper.contains("ADMIN")) {
            bg = ADMIN_SOFT;
            fg = ADMIN_INDIGO;
        } else if (upper.contains("PARTICIPANT")) {
            bg = PARTICIPANT_SOFT;
            fg = ACCENT_HOVER;
        } else if (upper.contains("DRAFT")) {
            bg = new Color(0xF1, 0xF5, 0xF9);
            fg = TEXT_SECONDARY;
        }

        return badge(labelText, bg, fg);
    }

    public static JLabel badge(String text, Color bgColor, Color fgColor) {
        return new StatusPillLabel(text, bgColor, fgColor);
    }

    /**
     * Reusable table cell renderer for status/role columns.
     * Preserves table selection colors and alternating zebra striping.
     */
    public static TableCellRenderer statusBadgeRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                String text = value != null ? value.toString() : "";
                JLabel pill = statusBadge(text);
                pill.setHorizontalAlignment(SwingConstants.CENTER);
                return wrapTableBadge(pill, table, isSelected, row);
            }
        };
    }

    /**
     * Reusable table cell renderer for percentage columns with pass/fail color pills.
     */
    public static TableCellRenderer percentageBadgeRenderer(double passThreshold) {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                String text = value != null ? value.toString() : "";
                double pct = 0;
                try {
                    pct = Double.parseDouble(text.replace("%", "").trim());
                } catch (Exception ignored) {
                }
                boolean passed = pct >= passThreshold;
                JLabel pill = badge(text,
                        passed ? SUCCESS_LIGHT : DANGER_LIGHT,
                        passed ? SUCCESS_TEXT : DANGER_TEXT);
                pill.setHorizontalAlignment(SwingConstants.CENTER);
                return wrapTableBadge(pill, table, isSelected, row);
            }
        };
    }

    private static JPanel wrapTableBadge(JLabel badge, JTable table, boolean isSelected, int row) {
        JPanel cell = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 6));
        cell.setBackground(resolveRowBackground(table, isSelected, row));
        cell.add(badge);
        return cell;
    }

    private static Color resolveRowBackground(JTable table, boolean isSelected, int row) {
        if (isSelected) {
            return SELECTED_ROW;
        }
        if (table != null) {
            Object hoveredObj = table.getClientProperty("scholar.hoveredRow");
            if (hoveredObj instanceof Integer hoveredRow && hoveredRow == row) {
                return HOVER_ROW;
            }
        }
        return row % 2 == 0 ? SURFACE : ZEBRA_ROW;
    }

    // ---- Initials Avatar & Graphics2D Vector Icons ----
    /** Builds a circular initials avatar badge (e.g., "SA" for "System Admin"). */
    public static JLabel initialsAvatar(String fullName, Color bgColor, int size) {
        String initials = extractInitials(fullName);
        Color fill = bgColor != null ? bgColor : ACCENT;
        JLabel avatar = new JLabel(initials, SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(fill);
                g2.fill(new Ellipse2D.Double(0, 0, getWidth(), getHeight()));
                g2.dispose();
                super.paintComponent(g);
            }
        };
        avatar.setFont(new Font(UI_FONT_FAMILY, Font.BOLD, Math.max(11, size / 3 + 1)));
        avatar.setForeground(Color.WHITE);
        avatar.setOpaque(false);
        Dimension dim = new Dimension(size, size);
        avatar.setPreferredSize(dim);
        avatar.setMinimumSize(dim);
        avatar.setMaximumSize(dim);
        return avatar;
    }

    /** Extracts up to two uppercase initials safely for avatar rendering. */
    public static String extractInitials(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "?";
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        }
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }

    /** Paints a crisp HiDPI-friendly geometric vector icon via Graphics2D. */
    public static Icon vectorIcon(IconType type, int size, Color color) {
        Color strokeColor = color != null ? color : TEXT;
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                try {
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
                    g2.translate(x, y);
                    g2.setColor(strokeColor);
                    float strokeWidth = Math.max(1.4f, size / 10.5f);
                    g2.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    drawVectorShape(g2, type, size);
                } finally {
                    g2.dispose();
                }
            }

            @Override
            public int getIconWidth() {
                return size;
            }

            @Override
            public int getIconHeight() {
                return size;
            }
        };
    }

    private static void drawVectorShape(Graphics2D g2, IconType type, int s) {
        float pad = s * 0.14f;
        float w = s - pad * 2;
        float mid = s / 2.0f;

        switch (type) {
            case DASHBOARD -> {
                float box = (w - 2) / 2.0f;
                g2.draw(new RoundRectangle2D.Float(pad, pad, box, box, 2.5f, 2.5f));
                g2.draw(new RoundRectangle2D.Float(pad + box + 2, pad, box, box, 2.5f, 2.5f));
                g2.draw(new RoundRectangle2D.Float(pad, pad + box + 2, box, box, 2.5f, 2.5f));
                g2.draw(new RoundRectangle2D.Float(pad + box + 2, pad + box + 2, box, box, 2.5f, 2.5f));
            }
            case QUIZ, QUESTIONS -> {
                g2.draw(new RoundRectangle2D.Float(pad + 1, pad, w - 2, w, 3, 3));
                g2.draw(new Line2D.Float(pad + 4, pad + w * 0.35f, s - pad - 4, pad + w * 0.35f));
                g2.draw(new Line2D.Float(pad + 4, pad + w * 0.62f, s - pad - 4, pad + w * 0.62f));
                g2.draw(new Line2D.Float(pad + 4, pad + w * 0.82f, mid + 2, pad + w * 0.82f));
            }
            case USERS, PROFILE -> {
                float r = w * 0.24f;
                g2.draw(new Ellipse2D.Float(mid - r, pad + 1, r * 2, r * 2));
                g2.drawArc(Math.round(pad + 1), Math.round(mid + 1), Math.round(w - 2), Math.round(w * 0.7f), 0, 180);
            }
            case APPROVAL, CHECK -> {
                g2.draw(new Line2D.Float(pad + 1, mid, mid - 1, s - pad - 2));
                g2.draw(new Line2D.Float(mid - 1, s - pad - 2, s - pad - 1, pad + 2));
            }
            case SETTINGS -> {
                float outerR = w * 0.36f;
                g2.draw(new Ellipse2D.Float(mid - outerR, mid - outerR, outerR * 2, outerR * 2));
                g2.draw(new Line2D.Float(mid, pad, mid, pad + 2));
                g2.draw(new Line2D.Float(mid, s - pad - 2, mid, s - pad));
                g2.draw(new Line2D.Float(pad, mid, pad + 2, mid));
                g2.draw(new Line2D.Float(s - pad - 2, mid, s - pad, mid));
            }
            case REPORTS, ANALYTICS -> {
                float base = s - pad;
                g2.draw(new Line2D.Float(pad, base, s - pad, base));
                g2.draw(new Rectangle2D.Float(pad + 2, mid + 1, w * 0.2f, base - (mid + 1)));
                g2.draw(new Rectangle2D.Float(mid - w * 0.1f, pad + w * 0.25f, w * 0.2f, base - (pad + w * 0.25f)));
                g2.draw(new Rectangle2D.Float(s - pad - w * 0.24f, pad + 1, w * 0.2f, base - (pad + 1)));
            }
            case CREATE -> {
                g2.draw(new Line2D.Float(mid, pad + 1, mid, s - pad - 1));
                g2.draw(new Line2D.Float(pad + 1, mid, s - pad - 1, mid));
            }
            case FEEDBACK -> {
                g2.draw(new RoundRectangle2D.Float(pad, pad + 1, w, w * 0.75f, 4, 4));
                g2.draw(new Line2D.Float(pad + 4, pad + w * 0.75f, pad + 2, s - pad));
            }
            case HISTORY, TIMER -> {
                g2.draw(new Ellipse2D.Float(pad, pad, w, w));
                g2.draw(new Line2D.Float(mid, pad + w * 0.25f, mid, mid));
                g2.draw(new Line2D.Float(mid, mid, mid + w * 0.25f, mid + w * 0.15f));
            }
            case LOGOUT -> {
                g2.draw(new Line2D.Float(pad, pad, mid, pad));
                g2.draw(new Line2D.Float(pad, pad, pad, s - pad));
                g2.draw(new Line2D.Float(pad, s - pad, mid, s - pad));
                g2.draw(new Line2D.Float(mid - 1, mid, s - pad, mid));
                g2.draw(new Line2D.Float(s - pad - 3, mid - 3, s - pad, mid));
                g2.draw(new Line2D.Float(s - pad - 3, mid + 3, s - pad, mid));
            }
            case SEARCH -> {
                float r = w * 0.34f;
                g2.draw(new Ellipse2D.Float(pad, pad, r * 2, r * 2));
                g2.draw(new Line2D.Float(pad + r * 1.7f, pad + r * 1.7f, s - pad, s - pad));
            }
            case REFRESH -> {
                g2.drawArc(Math.round(pad), Math.round(pad), Math.round(w), Math.round(w), 40, 290);
                g2.draw(new Line2D.Float(s - pad - 3, pad + 2, s - pad, pad + 5));
            }
            case CLOSE -> {
                g2.draw(new Line2D.Float(pad + 1, pad + 1, s - pad - 1, s - pad - 1));
                g2.draw(new Line2D.Float(s - pad - 1, pad + 1, pad + 1, s - pad - 1));
            }
            case EMPTY -> {
                g2.draw(new RoundRectangle2D.Float(pad, pad + 2, w, w - 2, 4, 4));
                g2.draw(new Line2D.Float(pad, mid + 1, s - pad, mid + 1));
            }
            case DATABASE -> {
                float h = w * 0.26f;
                g2.draw(new Ellipse2D.Float(pad + 1, pad, w - 2, h));
                g2.draw(new Line2D.Float(pad + 1, pad + h / 2, pad + 1, s - pad - h / 2));
                g2.draw(new Line2D.Float(s - pad - 1, pad + h / 2, s - pad - 1, s - pad - h / 2));
                g2.drawArc(Math.round(pad + 1), Math.round(s - pad - h), Math.round(w - 2), Math.round(h), 180, 180);
            }
            case EYE -> {
                g2.drawArc(Math.round(pad), Math.round(pad + w * 0.16f), Math.round(w), Math.round(w * 0.68f), 0, 180);
                g2.drawArc(Math.round(pad), Math.round(pad + w * 0.16f), Math.round(w), Math.round(w * 0.68f), 180, 180);
                float pr = w * 0.16f;
                g2.draw(new Ellipse2D.Float(mid - pr, mid - pr, pr * 2, pr * 2));
            }
            case LOCK -> {
                float bodyTop = mid - w * 0.05f;
                g2.draw(new RoundRectangle2D.Float(pad + 1, bodyTop, w - 2, w * 0.56f, 3, 3));
                g2.drawArc(Math.round(mid - w * 0.24f), Math.round(pad), Math.round(w * 0.48f), Math.round(w * 0.52f), 0, 180);
            }
            case MORTARBOARD -> {
                Path2D.Float cap = new Path2D.Float();
                cap.moveTo(mid, pad + 1);
                cap.lineTo(s - pad, mid - 1);
                cap.lineTo(mid, mid + 2);
                cap.lineTo(pad, mid - 1);
                cap.closePath();
                g2.draw(cap);
                g2.drawArc(Math.round(pad + w * 0.2f), Math.round(mid), Math.round(w * 0.6f), Math.round(w * 0.38f), 180, 180);
                g2.draw(new Line2D.Float(s - pad - 1, mid - 1, s - pad - 1, s - pad - 1));
            }
            case ARROW_RIGHT -> {
                g2.draw(new Line2D.Float(pad + 1, mid, s - pad - 1, mid));
                g2.draw(new Line2D.Float(mid + 1, pad + 2, s - pad - 1, mid));
                g2.draw(new Line2D.Float(mid + 1, s - pad - 2, s - pad - 1, mid));
            }
            case FLAG -> {
                g2.draw(new Line2D.Float(pad + 2, pad, pad + 2, s - pad));
                Path2D.Float flag = new Path2D.Float();
                flag.moveTo(pad + 2, pad + 1);
                flag.lineTo(s - pad - 1, pad + w * 0.26f);
                flag.lineTo(pad + 2, mid + 1);
                g2.draw(flag);
            }
            case SPARK -> {
                Path2D.Float bolt = new Path2D.Float();
                bolt.moveTo(mid + 1, pad);
                bolt.lineTo(pad + 2, mid + 1);
                bolt.lineTo(mid, mid + 1);
                bolt.lineTo(mid - 1, s - pad);
                bolt.lineTo(s - pad - 2, mid - 1);
                bolt.lineTo(mid, mid - 1);
                bolt.closePath();
                g2.draw(bolt);
            }
        }
    }

    /** Centered monospace cell renderer for IDs, durations, scores, and setting keys. */
    public static TableCellRenderer monoCellRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                c.setFont(monoFont());
                if (c instanceof JLabel lbl) {
                    lbl.setHorizontalAlignment(SwingConstants.CENTER);
                    lbl.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
                }
                c.setBackground(resolveRowBackground(table, isSelected, row));
                c.setForeground(TEXT);
                return c;
            }
        };
    }

    /** Centered standard cell renderer with hover and zebra striping preserved. */
    public static TableCellRenderer centeredCellRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                if (c instanceof JLabel lbl) {
                    lbl.setHorizontalAlignment(SwingConstants.CENTER);
                    lbl.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
                }
                c.setBackground(resolveRowBackground(table, isSelected, row));
                c.setForeground(TEXT);
                return c;
            }
        };
    }

    // ---- Modern JTable with 40px Rows, Hover Highlight, No Vertical Gridlines ----
    public static JTable readOnlyTable(DefaultTableModel model) {
        JTable table = new JTable(model) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        table.setFont(normalFont());
        table.setRowHeight(40);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setShowGrid(false);
        table.setShowHorizontalLines(false);
        table.setShowVerticalLines(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setSelectionBackground(SELECTED_ROW);
        table.setSelectionForeground(TEXT);
        table.setFillsViewportHeight(true);

        table.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                Object prev = table.getClientProperty("scholar.hoveredRow");
                if (!(prev instanceof Integer p) || p != row) {
                    table.putClientProperty("scholar.hoveredRow", row);
                    table.repaint();
                }
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                table.putClientProperty("scholar.hoveredRow", -1);
                table.repaint();
            }
        });

        JTableHeader header = table.getTableHeader();
        header.setFont(kickerFont().deriveFont(11f));
        header.setBackground(SURFACE_ELEVATED);
        header.setForeground(TEXT_SECONDARY);
        header.setPreferredSize(new Dimension(0, 40));
        header.setReorderingAllowed(false);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER));

        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value,
                                                           boolean isSelected, boolean hasFocus,
                                                           int row, int column) {
                Component c = super.getTableCellRendererComponent(t, value, isSelected, hasFocus, row, column);
                if (c instanceof JLabel label) {
                    label.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
                }
                c.setBackground(resolveRowBackground(t, isSelected, row));
                c.setForeground(TEXT);
                return c;
            }
        };
        table.setDefaultRenderer(Object.class, renderer);
        return table;
    }

    public static JScrollPane scroll(JComponent component) {
        JScrollPane scroll = new JScrollPane(component);
        scroll.setBorder(BorderFactory.createLineBorder(BORDER, 1));
        scroll.getViewport().setBackground(SURFACE);
        return scroll;
    }

    public static DefaultTableModel emptyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    public static JTableHeader header(JTable table) {
        return table.getTableHeader();
    }

    /**
     * Escapes special HTML characters so raw question/option text
     * (e.g., Java generics like List<Integer> or operators like &&, <, >)
     * renders literally inside Swing JLabel HTML blocks.
     */
    public static String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    // ---- Dialogs ----
    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Information", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static boolean confirm(Component parent, String message) {
        return JOptionPane.showConfirmDialog(parent, message, "Confirm Action",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    /** Displays a clean Scholar Studio modal inspection dialog scaled safely inside the owner window. */
    public static void showInspectionDialog(Component parent, String title, String subtitle,
                                            Color accentColor, JComponent content) {
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(0, SPACE_MD));
        root.setBackground(BACKGROUND);
        root.setBorder(BorderFactory.createEmptyBorder(SPACE_LG, SPACE_XL, SPACE_LG, SPACE_XL));

        root.add(sectionSurface(null, title, subtitle, accentColor, null), BorderLayout.NORTH);
        root.add(content, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        footer.setBackground(BACKGROUND);
        JButton closeBtn = withIcon(secondaryButton("Close"), IconType.CLOSE, 13, TEXT);
        closeBtn.addActionListener(e -> dialog.dispose());
        footer.add(closeBtn);
        root.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setSize(760, 560);
        dialog.setMinimumSize(new Dimension(620, 420));
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }
}
