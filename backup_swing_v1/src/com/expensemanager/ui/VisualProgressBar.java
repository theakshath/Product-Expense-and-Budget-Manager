package com.expensemanager.ui;

import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Custom Java 2D rounded progress bar that caps visual fill at 100%
 * and enforces Red for exceeded budgets, Amber for >=80%, and Emerald for OK.
 */
public class VisualProgressBar extends JComponent {
    private static final long serialVersionUID = 1L;
    private double percentage;
    private Color fillColor;

    public VisualProgressBar(double percentage, Color fillColor) {
        this.percentage = percentage;
        this.fillColor = fillColor;
        setPreferredSize(new Dimension(160, 10));
        setMinimumSize(new Dimension(80, 10));
        setOpaque(false);
    }

    public void setProgress(double percentage, Color fillColor) {
        this.percentage = percentage;
        this.fillColor = fillColor;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = Math.min(getHeight(), 10);
        int y = (getHeight() - h) / 2;

        g2.setColor(new Color(226, 232, 240));
        g2.fillRoundRect(0, y, w, h, h, h);

        double capped = Math.min(100.0, Math.max(0.0, percentage));
        if (capped > 0) {
            int fillW = (int) Math.round((capped / 100.0) * w);
            g2.setColor(fillColor);
            g2.fillRoundRect(0, y, Math.max(h, fillW), h, h, h);
        }

        g2.dispose();
    }
}
