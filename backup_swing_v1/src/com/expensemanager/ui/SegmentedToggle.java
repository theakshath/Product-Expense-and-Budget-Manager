package com.expensemanager.ui;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.SwingConstants;

/**
 * Modern pill-style segmented toggle control built with Java 2D.
 */
public class SegmentedToggle extends JPanel {
    private static final long serialVersionUID = 1L;
    private final List<String> options = new ArrayList<>();
    private final List<Color> activeColors = new ArrayList<>();
    private final List<JLabel> labels = new ArrayList<>();
    private int selectedIndex = 0;
    private Consumer<String> onChange;

    public SegmentedToggle(String[] items, Color[] colors) {
        setLayout(new GridLayout(1, items.length, 4, 0));
        setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        setOpaque(false);

        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            options.add(items[i]);
            activeColors.add(colors[i]);

            JLabel lbl = new JLabel(items[i], SwingConstants.CENTER);
            lbl.setFont(ThemePalette.FONT_BODY_BOLD);
            lbl.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            lbl.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
            lbl.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    setSelectedIndex(idx);
                    if (onChange != null) {
                        onChange.accept(options.get(idx));
                    }
                }
            });
            labels.add(lbl);
            add(lbl);
        }
        updateLabelStyles();
    }

    public void setOnChange(Consumer<String> onChange) {
        this.onChange = onChange;
    }

    public String getSelectedOption() {
        return options.get(selectedIndex);
    }

    public void setSelectedOption(String value) {
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).equalsIgnoreCase(value)) {
                setSelectedIndex(i);
                return;
            }
        }
    }

    public void setSelectedIndex(int idx) {
        if (idx >= 0 && idx < options.size()) {
            this.selectedIndex = idx;
            updateLabelStyles();
            repaint();
        }
    }

    private void updateLabelStyles() {
        for (int i = 0; i < labels.size(); i++) {
            labels.get(i).setForeground(i == selectedIndex ? Color.WHITE : ThemePalette.textSecondary());
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        g2.setColor(new Color(226, 232, 240));
        g2.fillRoundRect(0, 0, w, h, 14, 14);

        if (!labels.isEmpty()) {
            JLabel active = labels.get(selectedIndex);
            g2.setColor(activeColors.get(selectedIndex));
            g2.fillRoundRect(active.getX(), active.getY(), active.getWidth(), active.getHeight(), 10, 10);
        }

        g2.dispose();
        super.paintComponent(g);
    }
}
