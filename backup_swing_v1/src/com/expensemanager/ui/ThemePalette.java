package com.expensemanager.ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;

/**
 * Centralized fintech theme colors (Light & Dark themes), typography, and Swing
 * component styling helpers.
 */
public class ThemePalette {
    // Deep Navy Sidebar (#0B1120)
    public static final Color SIDEBAR_BG = new Color(11, 17, 32);
    public static final Color SIDEBAR_ACTIVE = new Color(30, 58, 138);
    public static final Color SIDEBAR_HOVER = new Color(23, 33, 54);
    public static final Color SIDEBAR_TEXT = new Color(226, 232, 240);
    public static final Color SIDEBAR_MUTED = new Color(148, 163, 184);

    // Core Fintech Palette
    public static final Color PRIMARY = new Color(37, 99, 235); // Royal Blue #2563EB
    public static final Color PRIMARY_DARK = new Color(29, 78, 216);
    public static final Color INCOME_GREEN = new Color(16, 185, 129); // Emerald Green #10B981
    public static final Color INCOME_BG = new Color(236, 253, 245);
    public static final Color EXPENSE_RED = new Color(239, 68, 68); // Coral Red #EF4444
    public static final Color EXPENSE_BG = new Color(254, 242, 242);
    public static final Color BALANCE_BLUE = new Color(37, 99, 235); // Royal Blue #2563EB
    public static final Color BALANCE_BG = new Color(239, 246, 255);
    public static final Color BUDGET_PURPLE = new Color(139, 92, 246); // Violet #8B5CF6
    public static final Color BUDGET_BG = new Color(245, 243, 255);
    public static final Color WARNING_AMBER = new Color(245, 158, 11); // Amber #F59E0B
    public static final Color WARNING_BG = new Color(255, 251, 235);
    public static final Color NEAR_ORANGE = new Color(234, 88, 12); // Deep Orange #EA580C
    public static final Color NEAR_BG = new Color(255, 247, 237);

    public static final Color TABLE_HEADER_BG = new Color(241, 245, 249);
    public static final Color TABLE_SELECTION_BG = new Color(239, 246, 255);

    private static boolean darkTheme = false;

    public static void setTheme(String themeName) {
        darkTheme = "Dark".equalsIgnoreCase(themeName);
    }

    public static boolean isDarkTheme() {
        return darkTheme;
    }

    public static Color contentBg() {
        return darkTheme ? new Color(15, 23, 42) : new Color(248, 250, 252);
    }

    public static Color cardBg() {
        return darkTheme ? new Color(30, 41, 59) : Color.WHITE;
    }

    public static Color subtleSurfaceBg() {
        return darkTheme ? new Color(51, 65, 85) : TABLE_HEADER_BG;
    }

    public static Color borderColor() {
        return darkTheme ? new Color(51, 65, 85) : new Color(226, 232, 240);
    }

    public static Color textPrimary() {
        return darkTheme ? new Color(241, 245, 249) : new Color(30, 41, 59);
    }

    public static Color textSecondary() {
        return darkTheme ? new Color(148, 163, 184) : new Color(100, 116, 139);
    }

    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 22);
    public static final Font FONT_SUBTITLE = new Font("Segoe UI", Font.BOLD, 15);
    public static final Font FONT_CARD_VALUE = new Font("Segoe UI", Font.BOLD, 21);
    public static final Font FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 12);

    public static Color parseHex(String hex, Color fallback) {
        if (hex == null || hex.isBlank()) {
            return fallback;
        }
        try {
            return Color.decode(hex.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /**
     * Applies consistent modern fintech styling to any JTable.
     */
    public static void styleTable(JTable table, int rowHeight) {
        table.setRowHeight(rowHeight);
        table.setFont(FONT_BODY);
        table.setForeground(textPrimary());
        table.setBackground(cardBg());
        table.setSelectionBackground(darkTheme ? new Color(30, 58, 138) : TABLE_SELECTION_BG);
        table.setSelectionForeground(textPrimary());
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(borderColor());
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_BODY_BOLD);
        header.setBackground(subtleSurfaceBg());
        header.setForeground(textSecondary());
        header.setPreferredSize(new Dimension(0, 34));
        header.setReorderingAllowed(false);
        header.setDefaultRenderer(new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean sel,
                    boolean foc, int r, int c) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(t, val, sel, foc, r, c);
                lbl.setBackground(subtleSurfaceBg());
                lbl.setForeground(textSecondary());
                lbl.setFont(FONT_BODY_BOLD);
                lbl.setHorizontalAlignment(SwingConstants.LEFT);
                lbl.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, borderColor()),
                        BorderFactory.createEmptyBorder(0, 10, 0, 10)));
                return lbl;
            }
        });
    }
}
