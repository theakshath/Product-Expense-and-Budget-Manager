package com.expensemanager.ui;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Draws crisp Java 2D vector icons for all 13 sidebar navigation items.
 */
public class SidebarIcon implements Icon {
    public enum Kind {
        DASHBOARD, ADD, TRANSACTIONS, BUDGETS, GOALS, RECURRING, BILLS,
        REPORTS, CALENDAR, CATEGORIES, SETTINGS, ABOUT, EXIT
    }

    private final Kind kind;
    private final Color color;
    private final int size = 18;

    public SidebarIcon(Kind kind, Color color) {
        this.kind = kind;
        this.color = color;
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(color);
        g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        switch (kind) {
            case DASHBOARD -> {
                g2.drawRoundRect(x + 1, y + 1, 6, 6, 2, 2);
                g2.drawRoundRect(x + 10, y + 1, 6, 6, 2, 2);
                g2.drawRoundRect(x + 1, y + 10, 6, 6, 2, 2);
                g2.drawRoundRect(x + 10, y + 10, 6, 6, 2, 2);
            }
            case ADD -> {
                g2.drawOval(x + 1, y + 1, 15, 15);
                g2.drawLine(x + 8, y + 5, x + 8, y + 12);
                g2.drawLine(x + 5, y + 8, x + 12, y + 8);
            }
            case TRANSACTIONS -> {
                g2.drawLine(x + 2, y + 5, x + 15, y + 5);
                g2.drawLine(x + 12, y + 2, x + 15, y + 5);
                g2.drawLine(x + 12, y + 8, x + 15, y + 5);
                g2.drawLine(x + 2, y + 12, x + 15, y + 12);
                g2.drawLine(x + 5, y + 9, x + 2, y + 12);
                g2.drawLine(x + 5, y + 15, x + 2, y + 12);
            }
            case BUDGETS -> {
                g2.drawRoundRect(x + 1, y + 3, 15, 12, 3, 3);
                g2.drawLine(x + 1, y + 7, x + 16, y + 7);
                g2.fillOval(x + 11, y + 10, 3, 3);
            }
            case GOALS -> {
                g2.drawOval(x + 2, y + 2, 14, 14);
                g2.drawOval(x + 5, y + 5, 8, 8);
                g2.fillOval(x + 8, y + 8, 2, 2);
            }
            case RECURRING -> {
                g2.drawArc(x + 2, y + 2, 13, 13, 25, 140);
                g2.drawArc(x + 2, y + 2, 13, 13, 205, 140);
                g2.drawLine(x + 13, y + 2, x + 15, y + 5);
                g2.drawLine(x + 4, y + 15, x + 2, y + 12);
            }
            case BILLS -> {
                g2.drawArc(x + 4, y + 2, 9, 9, 0, 180);
                g2.drawLine(x + 4, y + 6, x + 3, y + 12);
                g2.drawLine(x + 13, y + 6, x + 14, y + 12);
                g2.drawLine(x + 2, y + 12, x + 15, y + 12);
                g2.fillOval(x + 7, y + 14, 3, 2);
            }
            case REPORTS -> {
                g2.drawLine(x + 2, y + 15, x + 16, y + 15);
                g2.fillRect(x + 3, y + 9, 3, 6);
                g2.fillRect(x + 8, y + 5, 3, 10);
                g2.fillRect(x + 13, y + 2, 3, 13);
            }
            case CALENDAR -> {
                g2.drawRoundRect(x + 2, y + 3, 14, 13, 2, 2);
                g2.drawLine(x + 2, y + 7, x + 16, y + 7);
                g2.drawLine(x + 6, y + 1, x + 6, y + 4);
                g2.drawLine(x + 12, y + 1, x + 12, y + 4);
            }
            case CATEGORIES -> {
                g2.drawPolygon(new int[]{x + 2, x + 9, x + 16, x + 9, x + 2},
                        new int[]{y + 2, y + 2, y + 9, y + 16, y + 9}, 5);
                g2.fillOval(x + 5, y + 5, 3, 3);
            }
            case SETTINGS -> {
                g2.drawOval(x + 5, y + 5, 7, 7);
                g2.drawOval(x + 2, y + 2, 13, 13);
            }
            case ABOUT -> {
                g2.drawOval(x + 1, y + 1, 15, 15);
                g2.fillOval(x + 8, y + 4, 2, 2);
                g2.drawLine(x + 9, y + 8, x + 9, y + 13);
            }
            case EXIT -> {
                g2.drawLine(x + 9, y + 2, x + 3, y + 2);
                g2.drawLine(x + 3, y + 2, x + 3, y + 15);
                g2.drawLine(x + 3, y + 15, x + 9, y + 15);
                g2.drawLine(x + 7, y + 9, x + 15, y + 9);
                g2.drawLine(x + 12, y + 6, x + 15, y + 9);
                g2.drawLine(x + 12, y + 12, x + 15, y + 9);
            }
        }
        g2.dispose();
    }

    @Override
    public int getIconWidth() {
        return size;
    }

    @Override
    public int getIconHeight() {
        return size;
    }
}
