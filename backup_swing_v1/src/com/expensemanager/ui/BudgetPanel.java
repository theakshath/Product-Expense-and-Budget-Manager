package com.expensemanager.ui;

import com.expensemanager.manager.BudgetManager;
import com.expensemanager.manager.BudgetManager.BudgetStatus;
import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.SettingsManager;
import com.expensemanager.model.Budget;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Redesigned Manage Budgets screen featuring a rich category-based card grid
 * with Java 2D VisualProgressBar (red when exceeded, capped at 100%, actual % shown).
 */
public class BudgetPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final BudgetManager budgetManager;
    private final CategoryManager categoryManager;
    private final SettingsManager settingsManager;

    private YearMonth selectedMonth = YearMonth.now();
    private JLabel monthLabel;
    private JComboBox<String> categoryCombo;
    private JTextField limitField;

    private JLabel totalBudgetLbl;
    private JLabel totalSpentLbl;
    private JLabel remainingLbl;

    private CardLayout cardsViewLayout;
    private JPanel cardsViewContainer;
    private JPanel budgetCardsGrid;

    public BudgetPanel(BudgetManager budgetManager,
                       CategoryManager categoryManager,
                       SettingsManager settingsManager) {
        this.budgetManager = budgetManager;
        this.categoryManager = categoryManager;
        this.settingsManager = settingsManager;

        setLayout(new BorderLayout(16, 16));
        setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        setBackground(ThemePalette.contentBg());

        buildUI();
        refresh();
    }

    private void buildUI() {
        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setOpaque(false);

        // 1. Controls Card: Month Switcher + Set Budget Form
        RoundedPanel formCard = new RoundedPanel(new BorderLayout(12, 10));
        formCard.setBackground(ThemePalette.cardBg());
        formCard.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));
        formCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));

        JPanel monthBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        monthBar.setOpaque(false);
        RoundedButton prevBtn = new RoundedButton("\u2039 Prev", new Color(100, 116, 139), Color.WHITE);
        prevBtn.addActionListener(e -> {
            selectedMonth = selectedMonth.minusMonths(1);
            refresh();
        });
        monthLabel = new JLabel();
        monthLabel.setFont(ThemePalette.FONT_SUBTITLE);
        monthLabel.setForeground(ThemePalette.textPrimary());
        RoundedButton nextBtn = new RoundedButton("Next \u203A", new Color(100, 116, 139), Color.WHITE);
        nextBtn.addActionListener(e -> {
            selectedMonth = selectedMonth.plusMonths(1);
            refresh();
        });
        monthBar.add(prevBtn);
        monthBar.add(monthLabel);
        monthBar.add(nextBtn);

        JPanel setRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        setRow.setOpaque(false);
        categoryCombo = new JComboBox<>();
        categoryCombo.setPreferredSize(new Dimension(150, 34));
        limitField = new JTextField(10);
        limitField.setPreferredSize(new Dimension(120, 34));
        RoundedButton saveBtn = new RoundedButton("Set / Update Budget", ThemePalette.PRIMARY, Color.WHITE);
        saveBtn.addActionListener(e -> saveBudget());

        setRow.add(new JLabel("Category:"));
        setRow.add(categoryCombo);
        setRow.add(new JLabel("Monthly Limit:"));
        setRow.add(limitField);
        setRow.add(saveBtn);

        formCard.add(monthBar, BorderLayout.WEST);
        formCard.add(setRow, BorderLayout.EAST);
        top.add(formCard);
        top.add(Box.createVerticalStrut(14));

        // 2. Summary KPI Strip
        JPanel summaryGrid = new JPanel(new GridLayout(1, 3, 14, 14));
        summaryGrid.setOpaque(false);
        summaryGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));
        totalBudgetLbl = new JLabel();
        totalSpentLbl = new JLabel();
        remainingLbl = new JLabel();

        summaryGrid.add(createSummaryCard("Total Monthly Budget", totalBudgetLbl, ThemePalette.BUDGET_PURPLE));
        summaryGrid.add(createSummaryCard("Total Amount Spent", totalSpentLbl, ThemePalette.WARNING_AMBER));
        summaryGrid.add(createSummaryCard("Remaining Budget", remainingLbl, ThemePalette.INCOME_GREEN));
        top.add(summaryGrid);

        add(top, BorderLayout.NORTH);

        // 3. Category Budget Cards Grid
        cardsViewLayout = new CardLayout();
        cardsViewContainer = new JPanel(cardsViewLayout);
        cardsViewContainer.setOpaque(false);

        RoundedPanel emptyCard = new RoundedPanel(new BorderLayout(), 16);
        emptyCard.setBackground(ThemePalette.cardBg());
        JLabel emptyLbl = new JLabel("Create your first budget to start tracking your spending.", SwingConstants.CENTER);
        emptyLbl.setFont(ThemePalette.FONT_BODY);
        emptyLbl.setForeground(ThemePalette.textSecondary());
        emptyCard.add(emptyLbl, BorderLayout.CENTER);

        budgetCardsGrid = new JPanel(new GridLayout(0, 2, 16, 16));
        budgetCardsGrid.setOpaque(false);
        JPanel gridWrap = new JPanel(new BorderLayout());
        gridWrap.setOpaque(false);
        gridWrap.add(budgetCardsGrid, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(gridWrap);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(ThemePalette.contentBg());
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        cardsViewContainer.add(emptyCard, "EMPTY");
        cardsViewContainer.add(scroll, "CARDS");
        add(cardsViewContainer, BorderLayout.CENTER);
    }

    private RoundedPanel createSummaryCard(String title, JLabel valLbl, Color accent) {
        RoundedPanel card = new RoundedPanel(new BorderLayout(4, 4), 14);
        card.setBackground(ThemePalette.cardBg());
        card.setAccentColor(accent);
        card.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JLabel tLbl = new JLabel(title);
        tLbl.setFont(ThemePalette.FONT_SMALL);
        tLbl.setForeground(ThemePalette.textSecondary());

        valLbl.setFont(ThemePalette.FONT_CARD_VALUE);
        valLbl.setForeground(ThemePalette.textPrimary());

        card.add(tLbl, BorderLayout.NORTH);
        card.add(valLbl, BorderLayout.CENTER);
        return card;
    }

    private RoundedPanel createBudgetCategoryCard(Budget b) {
        double spent = budgetManager.getSpentAmount(b.getCategory(), selectedMonth);
        double rem = b.getLimitAmount() - spent;
        double pct = budgetManager.getUsagePercentage(b);
        BudgetStatus status = budgetManager.getBudgetStatus(b);

        Color statusColor = switch (status) {
            case EXCEEDED_100 -> ThemePalette.EXPENSE_RED;
            case NEAR_LIMIT_90 -> ThemePalette.NEAR_ORANGE;
            case APPROACHING_75 -> ThemePalette.WARNING_AMBER;
            default -> ThemePalette.INCOME_GREEN;
        };
        Color statusBg = switch (status) {
            case EXCEEDED_100 -> ThemePalette.EXPENSE_BG;
            case NEAR_LIMIT_90 -> ThemePalette.NEAR_BG;
            case APPROACHING_75 -> ThemePalette.WARNING_BG;
            default -> ThemePalette.INCOME_BG;
        };
        String statusText = status.getLabel().toUpperCase();

        RoundedPanel card = new RoundedPanel(new BorderLayout(10, 12), 16);
        card.setBackground(ThemePalette.cardBg());
        card.setAccentColor(statusColor);
        card.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));

        // Header: Category Name + Status Pill
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel catLbl = new JLabel(b.getCategory());
        catLbl.setFont(new Font("Segoe UI", Font.BOLD, 16));
        catLbl.setForeground(ThemePalette.textPrimary());

        RoundedPanel pill = new RoundedPanel(new FlowLayout(FlowLayout.CENTER, 10, 3), 10);
        pill.setBackground(statusBg);
        pill.setDrawBorder(false);
        pill.setDrawShadow(false);
        JLabel statusLbl = new JLabel(statusText);
        statusLbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        statusLbl.setForeground(statusColor);
        pill.add(statusLbl);

        header.add(catLbl, BorderLayout.WEST);
        header.add(pill, BorderLayout.EAST);
        card.add(header, BorderLayout.NORTH);

        // Center: Visual Progress Bar (capped at 100%, actual % displayed) + 3 Metrics
        JPanel center = new JPanel();
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        center.setOpaque(false);

        JPanel pctRow = new JPanel(new BorderLayout());
        pctRow.setOpaque(false);
        JLabel utilLbl = new JLabel(String.format("%.1f%% utilized", pct));
        utilLbl.setFont(ThemePalette.FONT_BODY_BOLD);
        utilLbl.setForeground(statusColor);
        pctRow.add(utilLbl, BorderLayout.WEST);
        center.add(pctRow);
        center.add(Box.createVerticalStrut(6));

        VisualProgressBar bar = new VisualProgressBar(pct, statusColor);
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 12));
        center.add(bar);
        center.add(Box.createVerticalStrut(12));

        JPanel metrics = new JPanel(new GridLayout(1, 3, 8, 0));
        metrics.setOpaque(false);
        metrics.add(createMetric("Budget", settingsManager.formatCurrency(b.getLimitAmount()), ThemePalette.textPrimary()));
        metrics.add(createMetric("Spent", settingsManager.formatCurrency(spent), ThemePalette.textPrimary()));
        metrics.add(createMetric("Remaining", settingsManager.formatCurrency(rem),
                rem >= 0 ? ThemePalette.INCOME_GREEN : ThemePalette.EXPENSE_RED));
        center.add(metrics);
        card.add(center, BorderLayout.CENTER);

        // Footer: Edit & Delete buttons
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        RoundedButton editBtn = new RoundedButton("Edit", ThemePalette.BALANCE_BLUE, Color.WHITE);
        editBtn.addActionListener(e -> editBudget(b));
        RoundedButton delBtn = new RoundedButton("Delete", ThemePalette.EXPENSE_RED, Color.WHITE);
        delBtn.addActionListener(e -> deleteBudget(b));
        footer.add(editBtn);
        footer.add(delBtn);
        card.add(footer, BorderLayout.SOUTH);

        return card;
    }

    private JPanel createMetric(String label, String value, Color valColor) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        l.setForeground(ThemePalette.textSecondary());
        JLabel v = new JLabel(value);
        v.setFont(ThemePalette.FONT_BODY_BOLD);
        v.setForeground(valColor);
        p.add(l);
        p.add(v);
        return p;
    }

    public final void refresh() {
        setBackground(ThemePalette.contentBg());
        monthLabel.setText(selectedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy")));

        String currentCat = (String) categoryCombo.getSelectedItem();
        categoryCombo.removeAllItems();
        for (String name : categoryManager.getCategoryNamesForType("EXPENSE")) {
            categoryCombo.addItem(name);
        }
        if (currentCat != null) {
            categoryCombo.setSelectedItem(currentCat);
        }

        double totalBudget = budgetManager.getTotalBudgetForMonth(selectedMonth);
        double totalSpent = budgetManager.getTotalSpentAgainstBudgets(selectedMonth);
        double remaining = totalBudget - totalSpent;

        totalBudgetLbl.setText(settingsManager.formatCurrency(totalBudget));
        totalSpentLbl.setText(settingsManager.formatCurrency(totalSpent));
        remainingLbl.setText(settingsManager.formatCurrency(remaining));
        remainingLbl.setForeground(remaining >= 0 ? ThemePalette.INCOME_GREEN : ThemePalette.EXPENSE_RED);

        budgetCardsGrid.removeAll();
        List<Budget> budgets = budgetManager.getBudgetsForMonth(selectedMonth);
        if (budgets.isEmpty()) {
            cardsViewLayout.show(cardsViewContainer, "EMPTY");
        } else {
            for (Budget b : budgets) {
                budgetCardsGrid.add(createBudgetCategoryCard(b));
            }
            cardsViewLayout.show(cardsViewContainer, "CARDS");
        }
        budgetCardsGrid.revalidate();
        budgetCardsGrid.repaint();
    }

    private void saveBudget() {
        String category = (String) categoryCombo.getSelectedItem();
        if (category == null || category.isBlank()) {
            JOptionPane.showMessageDialog(this, "Please select a category.");
            return;
        }
        double limit;
        try {
            limit = Double.parseDouble(limitField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Please enter a valid numeric budget limit.");
            return;
        }
        if (limit <= 0) {
            JOptionPane.showMessageDialog(this, "Budget limit must be greater than zero.");
            return;
        }
        budgetManager.setOrUpdateBudget(category, selectedMonth, limit);
        limitField.setText("");
        JOptionPane.showMessageDialog(this, "Budget saved for " + category + " (" + selectedMonth + ").");
    }

    private void editBudget(Budget b) {
        String input = JOptionPane.showInputDialog(this,
                "Enter new monthly limit for " + b.getCategory() + ":",
                String.valueOf(b.getLimitAmount()));
        if (input == null) {
            return;
        }
        try {
            double newLimit = Double.parseDouble(input.trim());
            if (newLimit <= 0) {
                JOptionPane.showMessageDialog(this, "Limit must be greater than zero.");
                return;
            }
            budgetManager.updateBudget(b.getId(), b.getCategory(), b.getMonth(), newLimit);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Invalid numeric value.");
        }
    }

    private void deleteBudget(Budget b) {
        int confirm = JOptionPane.showConfirmDialog(this,
                "Delete budget for " + b.getCategory() + " (" + b.getMonth() + ")?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            budgetManager.deleteBudget(b.getId());
        }
    }
}
