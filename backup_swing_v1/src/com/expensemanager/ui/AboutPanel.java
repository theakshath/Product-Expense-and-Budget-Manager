package com.expensemanager.ui;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.GridLayout;

/**
 * Redesigned 2-card About screen detailing features, OOP architecture, and technology stack.
 */
public class AboutPanel extends JPanel {
    private static final long serialVersionUID = 1L;

    public AboutPanel() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
        setBackground(ThemePalette.contentBg());

        JPanel cards = new JPanel(new GridLayout(1, 2, 20, 20));
        cards.setOpaque(false);

        RoundedPanel featuresCard = new RoundedPanel(new BorderLayout(12, 12));
        featuresCard.setBackground(ThemePalette.cardBg());
        featuresCard.setAccentColor(ThemePalette.PRIMARY);
        featuresCard.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));

        JLabel featTitle = new JLabel("Personal Expense & Budget Manager");
        featTitle.setFont(ThemePalette.FONT_SUBTITLE);
        featTitle.setForeground(ThemePalette.textPrimary());
        featuresCard.add(featTitle, BorderLayout.NORTH);

        JTextArea featInfo = createReadOnlyArea(
                "Version 2.0  •  Fintech Desktop Edition\n\n"
                + "Core Capabilities:\n"
                + "  • Real-time Financial Command Center with KPI cards\n"
                + "  • Custom Java 2D Donut, Bar & Progress Ring charts\n"
                + "  • Validated Income & Expense Ledger with live preview\n"
                + "  • Multi-criteria Transaction Search, Filter, Sort & Edit\n"
                + "  • Category-based Monthly Budgets with OK / Near Limit / Exceeded alerts\n"
                + "  • Daily, Weekly, Monthly & Budget Utilization Analytics\n"
                + "  • Custom Category Manager with Safe-Delete protection"
        );
        featuresCard.add(featInfo, BorderLayout.CENTER);

        RoundedPanel techCard = new RoundedPanel(new BorderLayout(12, 12));
        techCard.setBackground(ThemePalette.cardBg());
        techCard.setAccentColor(ThemePalette.INCOME_GREEN);
        techCard.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));

        JLabel techTitle = new JLabel("Architecture & Technology Stack");
        techTitle.setFont(ThemePalette.FONT_SUBTITLE);
        techTitle.setForeground(ThemePalette.textPrimary());
        techCard.add(techTitle, BorderLayout.NORTH);

        JTextArea techInfo = createReadOnlyArea(
                "Permitted Stack:\n"
                + "  • Java JDK 21 & Core Java\n"
                + "  • Java Swing & Java AWT (Responsive Layouts)\n"
                + "  • Java 2D Graphics2D (Charts, Rings, Bars & Icons)\n"
                + "  • Pure Core Java JSON Reader & Atomic JSON Writer\n\n"
                + "Object-Oriented Design:\n"
                + "  • Abstraction & Inheritance: FinancialRecord -> Transaction, Budget\n"
                + "  • Interfaces & Observer Pattern: DataStorage, DataChangeListener\n"
                + "  • Encapsulation, Constructor & Method Overloading\n"
                + "  • Exception Handling, Collections & Safe File I/O"
        );
        techCard.add(techInfo, BorderLayout.CENTER);

        cards.add(featuresCard);
        cards.add(techCard);

        JPanel topAlign = new JPanel(new BorderLayout());
        topAlign.setOpaque(false);
        topAlign.add(cards, BorderLayout.NORTH);
        add(topAlign, BorderLayout.CENTER);
    }

    private JTextArea createReadOnlyArea(String text) {
        JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setOpaque(false);
        area.setFont(ThemePalette.FONT_BODY);
        area.setForeground(ThemePalette.textPrimary());
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        return area;
    }
}
