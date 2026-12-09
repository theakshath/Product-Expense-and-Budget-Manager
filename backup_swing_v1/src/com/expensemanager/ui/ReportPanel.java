package com.expensemanager.ui;

import com.expensemanager.manager.BudgetManager;
import com.expensemanager.manager.BudgetManager.BudgetStatus;
import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.FinancialInsightsEngine;
import com.expensemanager.manager.FinancialInsightsEngine.HealthScoreResult;
import com.expensemanager.manager.ReportExporter;
import com.expensemanager.manager.SettingsManager;
import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.Budget;

import javax.swing.BorderFactory;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;

/**
 * Redesigned Reports, Analytics, Financial Intelligence & PDF/CSV Export screen.
 */
public class ReportPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final TransactionManager transactionManager;
    private final BudgetManager budgetManager;
    private final CategoryManager categoryManager;
    private final SettingsManager settingsManager;
    private final FinancialInsightsEngine insightsEngine;

    private CardLayout viewLayout;
    private JPanel viewContainer;

    private ChartPanel incomeVsExpenseChart;
    private ChartPanel categoryPieChart;
    private ChartPanel categoryBarChart;

    private DefaultTableModel categoryModel;
    private DefaultTableModel dailyModel;
    private DefaultTableModel weeklyModel;
    private DefaultTableModel monthlyModel;
    private DefaultTableModel budgetUtilModel;

    private JLabel scoreValLabel;
    private JTextArea factorsArea;
    private JTextArea insightsArea;

    public ReportPanel(TransactionManager transactionManager,
                       BudgetManager budgetManager,
                       CategoryManager categoryManager,
                       SettingsManager settingsManager,
                       FinancialInsightsEngine insightsEngine) {
        this.transactionManager = transactionManager;
        this.budgetManager = budgetManager;
        this.categoryManager = categoryManager;
        this.settingsManager = settingsManager;
        this.insightsEngine = insightsEngine;

        setLayout(new BorderLayout(16, 16));
        setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        setBackground(ThemePalette.contentBg());

        buildUI();
        refresh();
    }

    private void buildUI() {
        JPanel topBar = new JPanel(new BorderLayout(12, 0));
        topBar.setOpaque(false);

        SegmentedToggle tabToggle = new SegmentedToggle(
                new String[]{"Visual Analytics", "Daily / Weekly / Monthly", "Budget Utilization", "Financial Insights"},
                new Color[]{ThemePalette.PRIMARY, ThemePalette.PRIMARY, ThemePalette.BUDGET_PURPLE, ThemePalette.INCOME_GREEN}
        );
        tabToggle.setPreferredSize(new Dimension(680, 42));
        tabToggle.setOnChange(choice -> viewLayout.show(viewContainer, choice));
        topBar.add(tabToggle, BorderLayout.WEST);

        JPanel exportBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        exportBtns.setOpaque(false);
        RoundedButton pdfBtn = new RoundedButton("Export PDF", ThemePalette.EXPENSE_RED, Color.WHITE);
        pdfBtn.addActionListener(e -> exportPdf());
        RoundedButton csvTxBtn = new RoundedButton("CSV Transactions", ThemePalette.PRIMARY, Color.WHITE);
        csvTxBtn.addActionListener(e -> exportTransactionsCsv());
        RoundedButton csvSumBtn = new RoundedButton("CSV Summary", ThemePalette.INCOME_GREEN, Color.WHITE);
        csvSumBtn.addActionListener(e -> exportSummaryCsv());
        exportBtns.add(pdfBtn);
        exportBtns.add(csvTxBtn);
        exportBtns.add(csvSumBtn);
        topBar.add(exportBtns, BorderLayout.EAST);

        add(topBar, BorderLayout.NORTH);

        viewLayout = new CardLayout();
        viewContainer = new JPanel(viewLayout);
        viewContainer.setOpaque(false);

        // View 1: Visual Analytics
        JPanel visualTab = new JPanel(new GridLayout(2, 2, 16, 16));
        visualTab.setOpaque(false);

        RoundedPanel compareCard = new RoundedPanel(new BorderLayout());
        compareCard.setBackground(ThemePalette.cardBg());
        incomeVsExpenseChart = new ChartPanel(ChartPanel.ChartType.MONTHLY_BAR,
                "Income vs Expense Comparison", categoryManager, settingsManager);
        compareCard.add(incomeVsExpenseChart, BorderLayout.CENTER);

        RoundedPanel pieCard = new RoundedPanel(new BorderLayout());
        pieCard.setBackground(ThemePalette.cardBg());
        categoryPieChart = new ChartPanel(ChartPanel.ChartType.PIE,
                "Category Expense Share", categoryManager, settingsManager);
        pieCard.add(categoryPieChart, BorderLayout.CENTER);

        RoundedPanel hBarCard = new RoundedPanel(new BorderLayout());
        hBarCard.setBackground(ThemePalette.cardBg());
        categoryBarChart = new ChartPanel(ChartPanel.ChartType.HORIZONTAL_BAR,
                "Top Spending Categories", categoryManager, settingsManager);
        hBarCard.add(categoryBarChart, BorderLayout.CENTER);

        categoryModel = new DefaultTableModel(new String[]{"Category", "Total Spent", "Share (%)"}, 0);
        RoundedPanel catTableCard = createTableCard("Category-wise Breakdown", categoryModel);

        visualTab.add(compareCard);
        visualTab.add(pieCard);
        visualTab.add(hBarCard);
        visualTab.add(catTableCard);

        // View 2: Daily / Weekly / Monthly
        JPanel timeSummaryTab = new JPanel(new GridLayout(1, 3, 16, 16));
        timeSummaryTab.setOpaque(false);
        dailyModel = new DefaultTableModel(new String[]{"Date", "Expense"}, 0);
        weeklyModel = new DefaultTableModel(new String[]{"Week", "Expense"}, 0);
        monthlyModel = new DefaultTableModel(new String[]{"Month", "Expense"}, 0);
        timeSummaryTab.add(createTableCard("Daily Spending Analysis", dailyModel));
        timeSummaryTab.add(createTableCard("Weekly Spending Analysis", weeklyModel));
        timeSummaryTab.add(createTableCard("Monthly Spending Analysis", monthlyModel));

        // View 3: Budget Utilization
        budgetUtilModel = new DefaultTableModel(
                new String[]{"Month", "Category", "Budget Limit", "Spent", "Remaining", "Used (%)", "Status"}, 0);
        RoundedPanel budgetTab = createTableCard("Budget Utilization Analysis", budgetUtilModel);

        // View 4: Financial Insights & Health Score Breakdown
        JPanel insightsTab = new JPanel(new GridLayout(1, 2, 16, 16));
        insightsTab.setOpaque(false);

        RoundedPanel scoreCard = new RoundedPanel(new BorderLayout(12, 12));
        scoreCard.setBackground(ThemePalette.cardBg());
        scoreCard.setAccentColor(ThemePalette.PRIMARY);
        scoreCard.setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        scoreValLabel = new JLabel("Financial Health Score: 0 / 100");
        scoreValLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        scoreValLabel.setForeground(ThemePalette.textPrimary());
        scoreCard.add(scoreValLabel, BorderLayout.NORTH);
        factorsArea = new JTextArea();
        factorsArea.setEditable(false);
        factorsArea.setOpaque(false);
        factorsArea.setFont(ThemePalette.FONT_BODY);
        factorsArea.setForeground(ThemePalette.textPrimary());
        factorsArea.setLineWrap(true);
        factorsArea.setWrapStyleWord(true);
        scoreCard.add(factorsArea, BorderLayout.CENTER);

        RoundedPanel ruleInsightsCard = new RoundedPanel(new BorderLayout(12, 12));
        ruleInsightsCard.setBackground(ThemePalette.cardBg());
        ruleInsightsCard.setAccentColor(ThemePalette.INCOME_GREEN);
        ruleInsightsCard.setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        JLabel riTitle = new JLabel("Rule-Based Financial Intelligence");
        riTitle.setFont(ThemePalette.FONT_SUBTITLE);
        riTitle.setForeground(ThemePalette.textPrimary());
        ruleInsightsCard.add(riTitle, BorderLayout.NORTH);
        insightsArea = new JTextArea();
        insightsArea.setEditable(false);
        insightsArea.setOpaque(false);
        insightsArea.setFont(ThemePalette.FONT_BODY);
        insightsArea.setForeground(ThemePalette.textPrimary());
        insightsArea.setLineWrap(true);
        insightsArea.setWrapStyleWord(true);
        ruleInsightsCard.add(insightsArea, BorderLayout.CENTER);

        insightsTab.add(scoreCard);
        insightsTab.add(ruleInsightsCard);

        viewContainer.add(visualTab, "Visual Analytics");
        viewContainer.add(timeSummaryTab, "Daily / Weekly / Monthly");
        viewContainer.add(budgetTab, "Budget Utilization");
        viewContainer.add(insightsTab, "Financial Insights");

        add(viewContainer, BorderLayout.CENTER);
    }

    private RoundedPanel createTableCard(String title, DefaultTableModel model) {
        RoundedPanel card = new RoundedPanel(new BorderLayout(8, 10));
        card.setBackground(ThemePalette.cardBg());
        card.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        JLabel lbl = new JLabel(title);
        lbl.setFont(ThemePalette.FONT_SUBTITLE);
        lbl.setForeground(ThemePalette.textPrimary());
        card.add(lbl, BorderLayout.NORTH);

        JTable table = new JTable(model) {
            private static final long serialVersionUID = 1L;
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        ThemePalette.styleTable(table, 32);

        if (model == budgetUtilModel) {
            table.getColumnModel().getColumn(6).setCellRenderer(new DefaultTableCellRenderer() {
                private static final long serialVersionUID = 1L;
                @Override
                public Component getTableCellRendererComponent(JTable t, Object val, boolean sel, boolean foc, int r, int c) {
                    JLabel cell = (JLabel) super.getTableCellRendererComponent(t, val, sel, foc, r, c);
                    cell.setHorizontalAlignment(SwingConstants.CENTER);
                    String s = String.valueOf(val);
                    if (!sel) {
                        if ("Exceeded".equalsIgnoreCase(s)) {
                            cell.setForeground(ThemePalette.EXPENSE_RED);
                        } else if ("Near limit".equalsIgnoreCase(s)) {
                            cell.setForeground(ThemePalette.NEAR_ORANGE);
                        } else if ("Approaching limit".equalsIgnoreCase(s)) {
                            cell.setForeground(ThemePalette.WARNING_AMBER);
                        } else {
                            cell.setForeground(ThemePalette.INCOME_GREEN);
                        }
                    }
                    return cell;
                }
            });
        }

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(ThemePalette.cardBg());
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    public final void refresh() {
        setBackground(ThemePalette.contentBg());

        dailyModel.setRowCount(0);
        for (Map.Entry<LocalDate, Double> e : transactionManager.getDailyExpenseSummary().entrySet()) {
            dailyModel.addRow(new Object[]{settingsManager.formatDate(e.getKey()), settingsManager.formatCurrency(e.getValue())});
        }

        weeklyModel.setRowCount(0);
        for (Map.Entry<String, Double> e : transactionManager.getWeeklyExpenseSummary().entrySet()) {
            weeklyModel.addRow(new Object[]{e.getKey(), settingsManager.formatCurrency(e.getValue())});
        }

        monthlyModel.setRowCount(0);
        for (Map.Entry<YearMonth, Double> e : transactionManager.getMonthlyExpenseSummary().entrySet()) {
            monthlyModel.addRow(new Object[]{e.getKey().toString(), settingsManager.formatCurrency(e.getValue())});
        }

        Map<String, Double> catTotals = transactionManager.getExpenseByCategory();
        double totalExp = catTotals.values().stream().mapToDouble(Double::doubleValue).sum();
        categoryModel.setRowCount(0);
        catTotals.entrySet().stream()
                .sorted((a, b) -> Double.compare(b.getValue(), a.getValue()))
                .forEach(e -> {
                    double pct = totalExp > 0 ? (e.getValue() / totalExp) * 100.0 : 0.0;
                    categoryModel.addRow(new Object[]{
                            e.getKey(),
                            settingsManager.formatCurrency(e.getValue()),
                            String.format("%.1f%%", pct)
                    });
                });

        categoryPieChart.setPieData(catTotals);
        categoryBarChart.setPieData(catTotals);
        incomeVsExpenseChart.setMonthlyData(transactionManager.getMonthlyIncomeAndExpenses(12));

        budgetUtilModel.setRowCount(0);
        for (Budget b : budgetManager.getAllBudgets()) {
            double spent = budgetManager.getSpentAmount(b.getCategory(), b.getMonth());
            double rem = b.getLimitAmount() - spent;
            double pct = budgetManager.getUsagePercentage(b);
            BudgetStatus status = budgetManager.getBudgetStatus(b);
            budgetUtilModel.addRow(new Object[]{
                    b.getMonth().toString(),
                    b.getCategory(),
                    settingsManager.formatCurrency(b.getLimitAmount()),
                    settingsManager.formatCurrency(spent),
                    settingsManager.formatCurrency(rem),
                    String.format("%.1f%%", pct),
                    status.getLabel()
            });
        }

        HealthScoreResult hs = insightsEngine.calculateHealthScore();
        scoreValLabel.setText("Financial Health Score: " + hs.score() + " / 100 (" + hs.rating() + ")");
        StringBuilder fb = new StringBuilder("Score Factor Breakdown:\n\n");
        for (String f : hs.factors()) {
            fb.append("  \u2022 ").append(f).append("\n");
        }
        factorsArea.setText(fb.toString());

        StringBuilder ib = new StringBuilder();
        for (String ins : insightsEngine.generateInsights()) {
            ib.append("  \u2022 ").append(ins).append("\n\n");
        }
        insightsArea.setText(ib.toString());
    }

    private Path chooseSaveFile(String defaultName) {
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new File(defaultName));
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            return chooser.getSelectedFile().toPath();
        }
        return null;
    }

    private void exportPdf() {
        Path p = chooseSaveFile("financial_report.pdf");
        if (p == null) return;
        try {
            ReportExporter.exportFinancialReportPdf(p, transactionManager, budgetManager, settingsManager);
            JOptionPane.showMessageDialog(this, "PDF report exported to:\n" + p);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportTransactionsCsv() {
        Path p = chooseSaveFile("transactions_export.csv");
        if (p == null) return;
        try {
            ReportExporter.exportTransactionsCsv(p, transactionManager, settingsManager);
            JOptionPane.showMessageDialog(this, "CSV transactions exported to:\n" + p);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportSummaryCsv() {
        Path p = chooseSaveFile("financial_summary.csv");
        if (p == null) return;
        try {
            ReportExporter.exportSummaryCsv(p, transactionManager, budgetManager);
            JOptionPane.showMessageDialog(this, "CSV summary exported to:\n" + p);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Export failed: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
