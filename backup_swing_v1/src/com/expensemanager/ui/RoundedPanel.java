package com.expensemanager.ui;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.RoundRectangle2D;

/**
 * Custom JPanel with anti-aliased rounded corners, subtle soft shadow, border, and clipped top accent stripe.
 */
public class RoundedPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private int cornerRadius = 16;
    private Color accentColor = null;
    private boolean drawBorder = true;
    private boolean drawShadow = true;
    private boolean followThemeCardBg = false;

    public RoundedPanel() {
        super();
        setOpaque(false);
    }

    public RoundedPanel(LayoutManager layout) {
        super(layout);
        setOpaque(false);
    }

    public RoundedPanel(LayoutManager layout, int cornerRadius) {
        super(layout);
        this.cornerRadius = cornerRadius;
        setOpaque(false);
    }

    public void setAccentColor(Color accentColor) {
        this.accentColor = accentColor;
        repaint();
    }

    public void setDrawBorder(boolean drawBorder) {
        this.drawBorder = drawBorder;
        repaint();
    }

    public void setDrawShadow(boolean drawShadow) {
        this.drawShadow = drawShadow;
        repaint();
    }

    @Override
    public void setBackground(Color bg) {
        this.followThemeCardBg = (bg != null && (bg.equals(Color.WHITE) || bg.equals(new Color(30, 41, 59))));
        super.setBackground(bg);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        int shadowPad = drawShadow ? 2 : 0;
        int cardW = Math.max(1, w - shadowPad - 1);
        int cardH = Math.max(1, h - shadowPad - 1);

        if (drawShadow) {
            g2.setColor(new Color(15, 23, 42, 12));
            g2.fillRoundRect(2, 3, cardW, cardH, cornerRadius, cornerRadius);
            g2.setColor(new Color(15, 23, 42, 8));
            g2.fillRoundRect(1, 2, cardW, cardH, cornerRadius, cornerRadius);
        }

        Shape cardShape = new RoundRectangle2D.Double(0, 0, cardW, cardH, cornerRadius, cornerRadius);
        g2.setColor(followThemeCardBg ? ThemePalette.cardBg() : getBackground());
        g2.fill(cardShape);

        if (accentColor != null) {
            Shape prevClip = g2.getClip();
            g2.setClip(cardShape);
            g2.setColor(accentColor);
            g2.fillRect(0, 0, cardW, 4);
            g2.setClip(prevClip);
        }

        if (drawBorder) {
            g2.setColor(ThemePalette.borderColor());
            g2.setStroke(new BasicStroke(1f));
            g2.draw(cardShape);
        }

        g2.dispose();
        super.paintComponent(g);
    }
}
