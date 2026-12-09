package com.expensemanager.ui;

import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.List;

/**
 * Custom Java 2D subtle area/line sparkline for KPI cards.
 */
public class SparklinePanel extends JComponent {
    private static final long serialVersionUID = 1L;
    private List<Double> values;
    private Color lineColor;

    public SparklinePanel(List<Double> values, Color lineColor) {
        this.values = values;
        this.lineColor = lineColor;
        setPreferredSize(new Dimension(120, 24));
        setMinimumSize(new Dimension(80, 20));
        setOpaque(false);
    }

    public void setData(List<Double> values, Color lineColor) {
        this.values = values;
        this.lineColor = lineColor;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        if (values == null || values.size() < 2) {
            g2.setColor(new Color(lineColor.getRed(), lineColor.getGreen(), lineColor.getBlue(), 60));
            g2.setStroke(new BasicStroke(1.6f));
            g2.drawLine(0, h - 4, w, h - 4);
            g2.dispose();
            return;
        }

        double max = values.stream().mapToDouble(Double::doubleValue).max().orElse(1.0);
        double min = values.stream().mapToDouble(Double::doubleValue).min().orElse(0.0);
        double range = Math.max(1.0, max - min);

        Path2D.Double line = new Path2D.Double();
        Path2D.Double area = new Path2D.Double();
        int n = values.size();
        for (int i = 0; i < n; i++) {
            double x = (i * (double) (w - 4)) / (n - 1) + 2;
            double norm = (values.get(i) - min) / range;
            double y = (h - 4) - norm * (h - 8);
            if (i == 0) {
                line.moveTo(x, y);
                area.moveTo(x, h);
                area.lineTo(x, y);
            } else {
                line.lineTo(x, y);
                area.lineTo(x, y);
            }
        }
        area.lineTo(w - 2, h);
        area.closePath();

        g2.setPaint(new GradientPaint(0, 0,
                new Color(lineColor.getRed(), lineColor.getGreen(), lineColor.getBlue(), 55),
                0, h,
                new Color(lineColor.getRed(), lineColor.getGreen(), lineColor.getBlue(), 5)));
        g2.fill(area);

        g2.setColor(lineColor);
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(line);

        g2.dispose();
    }
}
