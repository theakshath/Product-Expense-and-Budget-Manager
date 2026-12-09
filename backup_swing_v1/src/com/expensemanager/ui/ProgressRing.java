package com.expensemanager.ui;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;

/**
 * Custom Java 2D circular progress ring for budget health indicators.
 */
public class ProgressRing extends JComponent {
    private static final long serialVersionUID = 1L;
    private double percentage;
    private Color ringColor;

    public ProgressRing(double percentage, Color ringColor) {
        this.percentage = percentage;
        this.ringColor = ringColor;
        setPreferredSize(new Dimension(52, 52));
        setMinimumSize(new Dimension(52, 52));
        setOpaque(false);
    }

    public void setProgress(double percentage, Color ringColor) {
        this.percentage = percentage;
        this.ringColor = ringColor;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int size = Math.min(getWidth(), getHeight()) - 8;
        int x = (getWidth() - size) / 2;
        int y = (getHeight() - size) / 2;
        float stroke = 5.5f;

        g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(new Color(226, 232, 240));
        g2.drawOval(x, y, size, size);

        double capped = Math.min(100.0, Math.max(0.0, percentage));
        double sweep = -(capped / 100.0) * 360.0;
        if (capped > 0) {
            g2.setColor(ringColor);
            g2.draw(new Arc2D.Double(x, y, size, size, 90.0, sweep, Arc2D.OPEN));
        }

        String label = String.format("%.0f%%", percentage);
        g2.setFont(new Font("Segoe UI", Font.BOLD, 11));
        g2.setColor(ThemePalette.textPrimary());
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(label, x + (size - fm.stringWidth(label)) / 2, y + (size + fm.getAscent()) / 2 - 2);

        g2.dispose();
    }
}
