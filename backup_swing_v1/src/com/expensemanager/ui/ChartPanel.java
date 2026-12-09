package com.expensemanager.ui;

import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.SettingsManager;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.Arc2D;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Custom Java 2D chart panel supporting Donut charts, Monthly Income vs Expense Bar charts,
 * and Category Horizontal Bar charts without any external charting library.
 */
public class ChartPanel extends JPanel {
    public enum ChartType {
        PIE,
        MONTHLY_BAR,
        HORIZONTAL_BAR
    }

    private final ChartType chartType;
    private final String title;
    private Map<String, Double> pieData = new LinkedHashMap<>();
    private Map<YearMonth, double[]> monthlyData = new LinkedHashMap<>();
    private final CategoryManager categoryManager;
    private final SettingsManager settingsManager;

    private static final Color[] FALLBACK_COLORS = {
            new Color(37, 99, 235),
            new Color(249, 115, 22),
            new Color(16, 185, 129),
            new Color(236, 72, 153),
            new Color(139, 92, 246),
            new Color(234, 179, 8),
            new Color(239, 68, 68),
            new Color(20, 184, 166)
    };

    public ChartPanel(ChartType chartType, String title,
                      CategoryManager categoryManager, SettingsManager settingsManager) {
        this.chartType = chartType;
        this.title = title;
        this.categoryManager = categoryManager;
        this.settingsManager = settingsManager;
        setOpaque(false);
        setPreferredSize(new Dimension(380, 270));
    }

    public void setPieData(Map<String, Double> data) {
        this.pieData = (data == null) ? new LinkedHashMap<>() : new LinkedHashMap<>(data);
        repaint();
    }

    public void setMonthlyData(Map<YearMonth, double[]> data) {
        this.monthlyData = (data == null) ? new LinkedHashMap<>() : new LinkedHashMap<>(data);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();

        g2.setFont(ThemePalette.FONT_SUBTITLE);
        g2.setColor(ThemePalette.textPrimary());
        g2.drawString(title, 18, 28);

        if (chartType == ChartType.PIE) {
            drawPieChart(g2, w, h);
        } else if (chartType == ChartType.MONTHLY_BAR) {
            drawMonthlyBarChart(g2, w, h);
        } else {
            drawHorizontalBarChart(g2, w, h);
        }

        g2.dispose();
    }

    private void drawPieChart(Graphics2D g2, int w, int h) {
        double total = pieData.values().stream().mapToDouble(Double::doubleValue).sum();
        if (total <= 0) {
            drawEmptyMessage(g2, w, h, "Your expense chart will appear after adding transactions.");
            return;
        }

        int topOffset = 46;
        int availH = h - topOffset - 18;
        int diameter = Math.max(96, Math.min(availH, (int) (w * 0.45)));
        int pieX = 24;
        int pieY = topOffset + (availH - diameter) / 2;

        double startAngle = 90.0;
        int colorIdx = 0;
        List<Map.Entry<String, Double>> entries = new ArrayList<>(pieData.entrySet());
        entries.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        List<Color> sliceColors = new ArrayList<>();
        for (Map.Entry<String, Double> entry : entries) {
            Color c = ThemePalette.parseHex(categoryManager.getColorHex(entry.getKey()),
                    FALLBACK_COLORS[colorIdx % FALLBACK_COLORS.length]);
            sliceColors.add(c);
            double sweep = -(entry.getValue() / total) * 360.0;
            Arc2D.Double arc = new Arc2D.Double(pieX, pieY, diameter, diameter, startAngle, sweep, Arc2D.PIE);
            g2.setColor(c);
            g2.fill(arc);
            if (entries.size() > 1) {
                g2.setColor(ThemePalette.cardBg());
                g2.setStroke(new BasicStroke(1.8f));
                g2.draw(arc);
            }
            startAngle += sweep;
            colorIdx++;
        }

        // Inner donut hole
        int hole = (int) (diameter * 0.56);
        int holeX = pieX + (diameter - hole) / 2;
        int holeY = pieY + (diameter - hole) / 2;
        g2.setColor(ThemePalette.cardBg());
        g2.fillOval(holeX, holeY, hole, hole);

        // Center total label
        g2.setFont(ThemePalette.FONT_SMALL);
        g2.setColor(ThemePalette.textSecondary());
        FontMetrics fmSmall = g2.getFontMetrics();
        String lbl = "Total Spent";
        g2.drawString(lbl, holeX + (hole - fmSmall.stringWidth(lbl)) / 2, holeY + hole / 2 - 4);

        g2.setFont(ThemePalette.FONT_BODY_BOLD);
        g2.setColor(ThemePalette.textPrimary());
        FontMetrics fmBold = g2.getFontMetrics();
        String totalStr = settingsManager.formatCurrency(total);
        if (fmBold.stringWidth(totalStr) > hole - 10) {
            totalStr = formatCompact(total);
        }
        g2.drawString(totalStr, holeX + (hole - fmBold.stringWidth(totalStr)) / 2, holeY + hole / 2 + 14);

        // Legend on the right
        int legendX = pieX + diameter + 26;
        int legendY = topOffset + 14;
        int maxItems = Math.min(entries.size(), Math.max(1, (h - legendY - 12) / 24));
        for (int i = 0; i < maxItems; i++) {
            Map.Entry<String, Double> e = entries.get(i);
            double pct = (e.getValue() / total) * 100.0;
            int rowY = legendY + i * 24;
            g2.setColor(sliceColors.get(i));
            g2.fillRoundRect(legendX, rowY, 10, 10, 4, 4);

            g2.setFont(ThemePalette.FONT_SMALL);
            g2.setColor(ThemePalette.textPrimary());
            String text = String.format("%s  (%.1f%%)", e.getKey(), pct);
            g2.drawString(text, legendX + 16, rowY + 9);
        }
    }

    private void drawMonthlyBarChart(Graphics2D g2, int w, int h) {
        if (monthlyData.isEmpty()) {
            drawEmptyMessage(g2, w, h, "Your monthly spending chart will appear after adding transactions.");
            return;
        }

        double maxVal = 1.0;
        for (double[] pair : monthlyData.values()) {
            maxVal = Math.max(maxVal, Math.max(pair[0], pair[1]));
        }

        int leftPad = 56;
        int rightPad = 22;
        int topPad = 54;
        int bottomPad = 40;
        int plotW = Math.max(100, w - leftPad - rightPad);
        int plotH = Math.max(80, h - topPad - bottomPad);

        // Legend at top-right
        g2.setFont(ThemePalette.FONT_SMALL);
        g2.setColor(ThemePalette.INCOME_GREEN);
        g2.fillRoundRect(w - 154, 18, 10, 10, 4, 4);
        g2.setColor(ThemePalette.textSecondary());
        g2.drawString("Income", w - 139, 27);

        g2.setColor(ThemePalette.EXPENSE_RED);
        g2.fillRoundRect(w - 84, 18, 10, 10, 4, 4);
        g2.setColor(ThemePalette.textSecondary());
        g2.drawString("Expense", w - 69, 27);

        // Dashed horizontal gridlines
        int gridLines = 4;
        Stroke defaultStroke = g2.getStroke();
        Stroke dashed = new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[]{4f, 4f}, 0f);
        g2.setFont(ThemePalette.FONT_SMALL);
        for (int i = 0; i <= gridLines; i++) {
            int y = topPad + (plotH * i) / gridLines;
            g2.setColor(ThemePalette.borderColor());
            g2.setStroke(i == gridLines ? defaultStroke : dashed);
            g2.drawLine(leftPad, y, leftPad + plotW, y);

            double val = maxVal * (gridLines - i) / gridLines;
            String label = formatCompact(val);
            g2.setColor(ThemePalette.textSecondary());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(label, leftPad - fm.stringWidth(label) - 8, y + 4);
        }
        g2.setStroke(defaultStroke);

        int count = monthlyData.size();
        int groupW = Math.max(32, plotW / Math.max(1, count));
        int barW = Math.max(10, Math.min(24, (groupW - 16) / 2));
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MMM yy");

        int idx = 0;
        for (Map.Entry<YearMonth, double[]> entry : monthlyData.entrySet()) {
            int groupCenterX = leftPad + idx * groupW + groupW / 2;
            double inc = entry.getValue()[0];
            double exp = entry.getValue()[1];

            int incH = (int) Math.round((inc / maxVal) * plotH);
            int expH = (int) Math.round((exp / maxVal) * plotH);
            int baseLine = topPad + plotH;

            g2.setColor(ThemePalette.INCOME_GREEN);
            if (incH > 0) {
                g2.fillRoundRect(groupCenterX - barW - 3, baseLine - incH, barW, incH, 5, 5);
            }

            g2.setColor(ThemePalette.EXPENSE_RED);
            if (expH > 0) {
                g2.fillRoundRect(groupCenterX + 3, baseLine - expH, barW, expH, 5, 5);
            }

            String mLabel = entry.getKey().format(fmt);
            g2.setColor(ThemePalette.textSecondary());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(mLabel, groupCenterX - fm.stringWidth(mLabel) / 2, baseLine + 18);
            idx++;
        }
    }

    private void drawHorizontalBarChart(Graphics2D g2, int w, int h) {
        double maxVal = pieData.values().stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
        if (maxVal <= 0) {
            drawEmptyMessage(g2, w, h, "Your expense chart will appear after adding transactions.");
            return;
        }
        List<Map.Entry<String, Double>> entries = new ArrayList<>(pieData.entrySet());
        entries.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));

        int top = 48;
        int rowH = 30;
        int maxRows = Math.min(entries.size(), Math.max(1, (h - top - 14) / rowH));
        int labelW = 110;
        int valueW = 95;
        int barAreaW = Math.max(80, w - labelW - valueW - 40);

        g2.setFont(ThemePalette.FONT_SMALL);
        for (int i = 0; i < maxRows; i++) {
            Map.Entry<String, Double> e = entries.get(i);
            int y = top + i * rowH;

            g2.setColor(ThemePalette.textPrimary());
            g2.drawString(e.getKey(), 18, y + 15);

            g2.setColor(ThemePalette.TABLE_HEADER_BG);
            g2.fillRoundRect(labelW + 12, y + 5, barAreaW, 12, 6, 6);

            int fillW = (int) Math.round((e.getValue() / maxVal) * barAreaW);
            Color c = ThemePalette.parseHex(categoryManager.getColorHex(e.getKey()),
                    FALLBACK_COLORS[i % FALLBACK_COLORS.length]);
            g2.setColor(c);
            g2.fillRoundRect(labelW + 12, y + 5, Math.max(6, fillW), 12, 6, 6);

            g2.setColor(ThemePalette.textSecondary());
            g2.drawString(settingsManager.formatCurrency(e.getValue()), labelW + barAreaW + 20, y + 15);
        }
    }

    private void drawEmptyMessage(Graphics2D g2, int w, int h, String msg) {
        g2.setFont(ThemePalette.FONT_BODY);
        g2.setColor(ThemePalette.textSecondary());
        FontMetrics fm = g2.getFontMetrics();
        g2.drawString(msg, Math.max(16, (w - fm.stringWidth(msg)) / 2), h / 2 + 4);
    }

    private String formatCompact(double val) {
        if (val >= 1_000_000) {
            return String.format("%.1fM", val / 1_000_000);
        }
        if (val >= 1_000) {
            return String.format("%.1fK", val / 1_000);
        }
        return String.format("%.0f", val);
    }
}
