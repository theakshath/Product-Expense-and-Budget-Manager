package com.expensemanager.ui;

import com.expensemanager.manager.BillReminderManager;
import com.expensemanager.manager.BudgetManager;
import com.expensemanager.manager.BudgetManager.BudgetStatus;
import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.FinancialInsightsEngine;
import com.expensemanager.manager.FinancialInsightsEngine.HealthScoreResult;
import com.expensemanager.manager.SavingsGoalManager;
import com.expensemanager.manager.SettingsManager;
import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.BillReminder;
import com.expensemanager.model.Budget;
import com.expensemanager.model.SavingsGoal;
import com.expensemanager.model.Transaction;
import com.expensemanager.model.Transaction.TransactionType;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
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
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Premium Fintech Dashboard matching the complete command-center composition:
 * - Welcome Banner + Financial Health Score Card
 * - 4 Primary KPI Cards (Income, Expenses, Balance with Sparklines; Monthly Budget with Bar)
 * - 3 Secondary Cards (Budget Spent Ring, Savings Rate, Top Spending Category)
 * - Middle Row: Donut Chart + Bar Chart + Right Rail (Smart Insights, Upcoming Bills, Savings Goal)
 * - Bottom Row: Recent Transactions + Monthly Budget Progress
 */
public class DashboardPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final TransactionManager transactionManager;
    private final BudgetManager budgetManager;
    private final CategoryManager categoryManager;
    private final SettingsManager settingsManager;
    private final SavingsGoalManager savingsGoalManager;
    private final BillReminderManager billReminderManager;
    private final FinancialInsightsEngine insightsEngine;
    private final Consumer<String> navigator;
    private final Consumer<TransactionType> quickAddAction;

    private JLabel welcomeTitleLabel;
    private JLabel welcomeSubLabel;
    private JLabel healthScoreValueLabel;
    private JLabel healthRatingLabel;

    private JLabel incomeValueLabel;
    private JLabel expenseValueLabel;
    private JLabel balanceValueLabel;
    private JLabel totalBudgetValueLabel;
    private SparklinePanel incomeSpark;
    private SparklinePanel expenseSpark;
    private SparklinePanel balanceSpark;
    private VisualProgressBar budgetMiniBar;

    private ProgressRing budgetSpentRing;
    private JLabel budgetSpentSubLabel;
    private JLabel savingsRateValueLabel;
    private JLabel savingsAmountSubLabel;
    private JLabel topCategoryValueLabel;

    private ChartPanel pieChartPanel;
    private ChartPanel barChartPanel;
    private JPanel insightsListPanel;
    private JLabel upcomingBillsLabel;
    private JLabel savingsGoalSummaryLabel;
    private VisualProgressBar savingsGoalMiniBar;

    private DefaultTableModel recentTableModel;
    private CardLayout recentCardLayout;
    private JPanel recentContentPanel;
    private JPanel budgetHealthListPanel;

    public DashboardPanel(TransactionManager transactionManager,
                          BudgetManager budgetManager,
                          CategoryManager categoryManager,
                          SettingsManager settingsManager,
                          SavingsGoalManager savingsGoalManager,
                          BillReminderManager billReminderManager,
                          FinancialInsightsEngine insightsEngine,
                          Consumer<String> navigator,
                          Consumer<TransactionType> quickAddAction) {
        this.transactionManager = transactionManager;
        this.budgetManager = budgetManager;
        this.categoryManager = categoryManager;
        this.settingsManager = settingsManager;
        this.savingsGoalManager = savingsGoalManager;
        this.billReminderManager = billReminderManager;
        this.insightsEngine = insightsEngine;
        this.navigator = navigator;
        this.quickAddAction = quickAddAction;

        setLayout(new BorderLayout());
        setBackground(ThemePalette.contentBg());

        buildUI();
        refresh();
    }

    private void buildUI() {
        JPanel container = new JPanel();
        container.setLayout(new BoxLayout(container, BoxLayout.Y_AXIS));
        container.setOpaque(false);
        container.setBorder(BorderFactory.createEmptyBorder(18, 22, 24, 22));

        // 1. Top Row: Welcome Banner + Financial Health Score Card
        JPanel heroRow = new JPanel(new GridBagLayout());
        heroRow.setOpaque(false);
        heroRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        GridBagConstraints hGbc = new GridBagConstraints();
        hGbc.fill = GridBagConstraints.BOTH;
        hGbc.gridy = 0;
        hGbc.weighty = 1.0;

        RoundedPanel welcomeBanner = new RoundedPanel(new BorderLayout(12, 6), 16);
        welcomeBanner.setBackground(ThemePalette.cardBg());
        welcomeBanner.setAccentColor(ThemePalette.PRIMARY);
        welcomeBanner.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));

        JPanel welcomeText = new JPanel();
        welcomeText.setLayout(new BoxLayout(welcomeText, BoxLayout.Y_AXIS));
        welcomeText.setOpaque(false);
        welcomeTitleLabel = new JLabel("Welcome Back!");
        welcomeTitleLabel.setFont(new Font("Segoe UI", Font.BOLD, 20));
        welcomeTitleLabel.setForeground(ThemePalette.textPrimary());
        welcomeSubLabel = new JLabel("Take control of your finances, one smart decision at a time.");
        welcomeSubLabel.setFont(ThemePalette.FONT_SMALL);
        welcomeSubLabel.setForeground(ThemePalette.textSecondary());
        welcomeText.add(welcomeTitleLabel);
        welcomeText.add(Box.createVerticalStrut(3));
        welcomeText.add(welcomeSubLabel);

        JPanel quickActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        quickActions.setOpaque(false);
        RoundedButton addExpBtn = new RoundedButton("+ Expense", ThemePalette.EXPENSE_RED, Color.WHITE);
        addExpBtn.addActionListener(e -> quickAddAction.accept(TransactionType.EXPENSE));
        RoundedButton addIncBtn = new RoundedButton("+ Income", ThemePalette.INCOME_GREEN, Color.WHITE);
        addIncBtn.addActionListener(e -> quickAddAction.accept(TransactionType.INCOME));
        quickActions.add(addExpBtn);
        quickActions.add(addIncBtn);

        welcomeBanner.add(welcomeText, BorderLayout.CENTER);
        welcomeBanner.add(quickActions, BorderLayout.EAST);

        // Health Score Card
        RoundedPanel healthScoreCard = new RoundedPanel(new BorderLayout(12, 4), 16);
        healthScoreCard.setBackground(new Color(15, 23, 42));
        healthScoreCard.setDrawBorder(false);
        healthScoreCard.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JLabel hsTitle = new JLabel("Financial Health Score");
        hsTitle.setFont(ThemePalette.FONT_SMALL);
        hsTitle.setForeground(new Color(148, 163, 184));

        JPanel hsCenter = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        hsCenter.setOpaque(false);
        healthScoreValueLabel = new JLabel("0 / 100");
        healthScoreValueLabel.setFont(new Font("Segoe UI", Font.BOLD, 22));
        healthScoreValueLabel.setForeground(Color.WHITE);
        healthRatingLabel = new JLabel("No Data");
        healthRatingLabel.setFont(new Font("Segoe UI", Font.BOLD, 11));
        healthRatingLabel.setForeground(ThemePalette.INCOME_GREEN);
        hsCenter.add(healthScoreValueLabel);
        hsCenter.add(healthRatingLabel);

        healthScoreCard.add(hsTitle, BorderLayout.NORTH);
        healthScoreCard.add(hsCenter, BorderLayout.CENTER);

        hGbc.gridx = 0; hGbc.weightx = 0.72; hGbc.insets = new Insets(0, 0, 0, 12);
        heroRow.add(welcomeBanner, hGbc);
        hGbc.gridx = 1; hGbc.weightx = 0.28; hGbc.insets = new Insets(0, 0, 0, 0);
        heroRow.add(healthScoreCard, hGbc);

        container.add(heroRow);
        container.add(Box.createVerticalStrut(14));

        // 2. 4 Primary KPI Cards
        JPanel primaryCards = new JPanel(new GridLayout(1, 4, 14, 14));
        primaryCards.setOpaque(false);
        primaryCards.setMaximumSize(new Dimension(Integer.MAX_VALUE, 122));

        incomeValueLabel = new JLabel();
        expenseValueLabel = new JLabel();
        balanceValueLabel = new JLabel();
        totalBudgetValueLabel = new JLabel();

        incomeSpark = new SparklinePanel(List.of(), ThemePalette.INCOME_GREEN);
        expenseSpark = new SparklinePanel(List.of(), ThemePalette.EXPENSE_RED);
        balanceSpark = new SparklinePanel(List.of(), ThemePalette.BALANCE_BLUE);
        budgetMiniBar = new VisualProgressBar(0, ThemePalette.BUDGET_PURPLE);

        primaryCards.add(createSparkKpiCard("Total Income", incomeValueLabel, ThemePalette.INCOME_GREEN, incomeSpark));
        primaryCards.add(createSparkKpiCard("Total Expenses", expenseValueLabel, ThemePalette.EXPENSE_RED, expenseSpark));
        primaryCards.add(createSparkKpiCard("Available Balance", balanceValueLabel, ThemePalette.BALANCE_BLUE, balanceSpark));
        primaryCards.add(createBudgetKpiCard());

        container.add(primaryCards);
        container.add(Box.createVerticalStrut(12));

        // 3. 3 Secondary Cards: Budget Spent Ring, Savings Rate, Top Spending Category
        JPanel secondaryCards = new JPanel(new GridLayout(1, 3, 14, 14));
        secondaryCards.setOpaque(false);
        secondaryCards.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));

        budgetSpentRing = new ProgressRing(0, ThemePalette.PRIMARY);
        budgetSpentSubLabel = new JLabel();
        RoundedPanel spentCard = new RoundedPanel(new BorderLayout(12, 4), 14);
        spentCard.setBackground(ThemePalette.cardBg());
        spentCard.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        JPanel spentInfo = new JPanel();
        spentInfo.setLayout(new BoxLayout(spentInfo, BoxLayout.Y_AXIS));
        spentInfo.setOpaque(false);
        JLabel bsTitle = new JLabel("Budget Spent");
        bsTitle.setFont(ThemePalette.FONT_SMALL);
        bsTitle.setForeground(ThemePalette.textSecondary());
        budgetSpentSubLabel.setFont(ThemePalette.FONT_BODY_BOLD);
        budgetSpentSubLabel.setForeground(ThemePalette.textPrimary());
        spentInfo.add(bsTitle);
        spentInfo.add(budgetSpentSubLabel);
        spentCard.add(budgetSpentRing, BorderLayout.WEST);
        spentCard.add(spentInfo, BorderLayout.CENTER);

        savingsRateValueLabel = new JLabel();
        savingsAmountSubLabel = new JLabel();
        RoundedPanel savingsCard = new RoundedPanel(new BorderLayout(8, 4), 14);
        savingsCard.setBackground(ThemePalette.cardBg());
        savingsCard.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        JLabel srTitle = new JLabel("Savings Rate");
        srTitle.setFont(ThemePalette.FONT_SMALL);
        srTitle.setForeground(ThemePalette.textSecondary());
        savingsRateValueLabel.setFont(ThemePalette.FONT_SUBTITLE);
        savingsRateValueLabel.setForeground(ThemePalette.INCOME_GREEN);
        savingsAmountSubLabel.setFont(ThemePalette.FONT_SMALL);
        savingsAmountSubLabel.setForeground(ThemePalette.textSecondary());
        savingsCard.add(srTitle, BorderLayout.NORTH);
        savingsCard.add(savingsRateValueLabel, BorderLayout.CENTER);
        savingsCard.add(savingsAmountSubLabel, BorderLayout.SOUTH);

        topCategoryValueLabel = new JLabel();
        RoundedPanel topCatCard = new RoundedPanel(new BorderLayout(8, 4), 14);
        topCatCard.setBackground(ThemePalette.cardBg());
        topCatCard.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        JLabel tcTitle = new JLabel("Top Spending Category");
        tcTitle.setFont(ThemePalette.FONT_SMALL);
        tcTitle.setForeground(ThemePalette.textSecondary());
        topCategoryValueLabel.setFont(ThemePalette.FONT_SUBTITLE);
        topCategoryValueLabel.setForeground(ThemePalette.textPrimary());
        topCatCard.add(tcTitle, BorderLayout.NORTH);
        topCatCard.add(topCategoryValueLabel, BorderLayout.CENTER);

        secondaryCards.add(spentCard);
        secondaryCards.add(savingsCard);
        secondaryCards.add(topCatCard);
        container.add(secondaryCards);
        container.add(Box.createVerticalStrut(14));

        // 4. Middle Row: Donut + Bar Chart + Right Rail (Insights, Upcoming Bills, Savings Goal)
        JPanel middleRow = new JPanel(new GridBagLayout());
        middleRow.setOpaque(false);
        middleRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 320));
        GridBagConstraints mGbc = new GridBagConstraints();
        mGbc.fill = GridBagConstraints.BOTH;
        mGbc.gridy = 0;
        mGbc.weighty = 1.0;

        RoundedPanel pieCard = new RoundedPanel(new BorderLayout());
        pieCard.setBackground(ThemePalette.cardBg());
        pieCard.setPreferredSize(new Dimension(280, 290));
        pieChartPanel = new ChartPanel(ChartPanel.ChartType.PIE, "Expenses by Category",
                categoryManager, settingsManager);
        pieCard.add(pieChartPanel, BorderLayout.CENTER);

        RoundedPanel barCard = new RoundedPanel(new BorderLayout());
        barCard.setBackground(ThemePalette.cardBg());
        barCard.setPreferredSize(new Dimension(360, 290));
        barChartPanel = new ChartPanel(ChartPanel.ChartType.MONTHLY_BAR, "Monthly Income vs Expenses",
                categoryManager, settingsManager);
        barCard.add(barChartPanel, BorderLayout.CENTER);

        // Right Rail Stack
        JPanel rightRail = new JPanel();
        rightRail.setLayout(new BoxLayout(rightRail, BoxLayout.Y_AXIS));
        rightRail.setOpaque(false);
        rightRail.setPreferredSize(new Dimension(280, 290));

        RoundedPanel insightsCard = new RoundedPanel(new BorderLayout(6, 6), 14);
        insightsCard.setBackground(ThemePalette.cardBg());
        insightsCard.setAccentColor(ThemePalette.INCOME_GREEN);
        insightsCard.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        JLabel insTitle = new JLabel("Smart Insights");
        insTitle.setFont(ThemePalette.FONT_BODY_BOLD);
        insTitle.setForeground(ThemePalette.textPrimary());
        insightsCard.add(insTitle, BorderLayout.NORTH);
        insightsListPanel = new JPanel();
        insightsListPanel.setLayout(new BoxLayout(insightsListPanel, BoxLayout.Y_AXIS));
        insightsListPanel.setOpaque(false);
        insightsCard.add(insightsListPanel, BorderLayout.CENTER);

        RoundedPanel billsCard = new RoundedPanel(new BorderLayout(4, 4), 14);
        billsCard.setBackground(ThemePalette.cardBg());
        billsCard.setAccentColor(ThemePalette.WARNING_AMBER);
        billsCard.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        JLabel billTitle = new JLabel("Upcoming Bills");
        billTitle.setFont(ThemePalette.FONT_BODY_BOLD);
        billTitle.setForeground(ThemePalette.textPrimary());
        upcomingBillsLabel = new JLabel();
        upcomingBillsLabel.setFont(ThemePalette.FONT_SMALL);
        upcomingBillsLabel.setForeground(ThemePalette.textSecondary());
        billsCard.add(billTitle, BorderLayout.NORTH);
        billsCard.add(upcomingBillsLabel, BorderLayout.CENTER);

        RoundedPanel goalCard = new RoundedPanel(new BorderLayout(4, 6), 14);
        goalCard.setBackground(ThemePalette.cardBg());
        goalCard.setAccentColor(ThemePalette.BUDGET_PURPLE);
        goalCard.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        JLabel goalTitle = new JLabel("Savings Goal");
        goalTitle.setFont(ThemePalette.FONT_BODY_BOLD);
        goalTitle.setForeground(ThemePalette.textPrimary());
        savingsGoalSummaryLabel = new JLabel();
        savingsGoalSummaryLabel.setFont(ThemePalette.FONT_SMALL);
        savingsGoalSummaryLabel.setForeground(ThemePalette.textSecondary());
        savingsGoalMiniBar = new VisualProgressBar(0, ThemePalette.BUDGET_PURPLE);
        goalCard.add(goalTitle, BorderLayout.NORTH);
        goalCard.add(savingsGoalSummaryLabel, BorderLayout.CENTER);
        goalCard.add(savingsGoalMiniBar, BorderLayout.SOUTH);

        rightRail.add(insightsCard);
        rightRail.add(Box.createVerticalStrut(10));
        rightRail.add(billsCard);
        rightRail.add(Box.createVerticalStrut(10));
        rightRail.add(goalCard);

        mGbc.gridx = 0; mGbc.weightx = 0.30; mGbc.insets = new Insets(0, 0, 0, 10);
        middleRow.add(pieCard, mGbc);
        mGbc.gridx = 1; mGbc.weightx = 0.40; mGbc.insets = new Insets(0, 0, 0, 10);
        middleRow.add(barCard, mGbc);
        mGbc.gridx = 2; mGbc.weightx = 0.30; mGbc.insets = new Insets(0, 0, 0, 0);
        middleRow.add(rightRail, mGbc);

        container.add(middleRow);
        container.add(Box.createVerticalStrut(14));

        // 5. Bottom Row: Recent Transactions & Monthly Budget Progress
        JPanel bottomRow = new JPanel(new GridLayout(1, 2, 14, 14));
        bottomRow.setOpaque(false);
        bottomRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 260));
        bottomRow.add(createRecentTransactionsCard());
        bottomRow.add(createBudgetHealthCard());
        container.add(bottomRow);

        JScrollPane mainScroll = new JScrollPane(container);
        mainScroll.setBorder(BorderFactory.createEmptyBorder());
        mainScroll.getViewport().setBackground(ThemePalette.contentBg());
        mainScroll.getVerticalScrollBar().setUnitIncrement(16);
        add(mainScroll, BorderLayout.CENTER);
    }

    private RoundedPanel createSparkKpiCard(String title, JLabel valueLabel, Color accent, SparklinePanel spark) {
        RoundedPanel card = new RoundedPanel(new BorderLayout(6, 6), 14);
        card.setBackground(ThemePalette.cardBg());
        card.setAccentColor(accent);
        card.setBorder(BorderFactory.createEmptyBorder(14, 16, 10, 16));

        JLabel tLbl = new JLabel(title);
        tLbl.setFont(ThemePalette.FONT_SMALL);
        tLbl.setForeground(ThemePalette.textSecondary());

        valueLabel.setFont(ThemePalette.FONT_CARD_VALUE);
        valueLabel.setForeground(ThemePalette.textPrimary());

        card.add(tLbl, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        card.add(spark, BorderLayout.SOUTH);
        return card;
    }

    private RoundedPanel createBudgetKpiCard() {
        RoundedPanel card = new RoundedPanel(new BorderLayout(6, 8), 14);
        card.setBackground(ThemePalette.cardBg());
        card.setAccentColor(ThemePalette.BUDGET_PURPLE);
        card.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        JLabel tLbl = new JLabel("Monthly Budget");
        tLbl.setFont(ThemePalette.FONT_SMALL);
        tLbl.setForeground(ThemePalette.textSecondary());

        totalBudgetValueLabel.setFont(ThemePalette.FONT_CARD_VALUE);
        totalBudgetValueLabel.setForeground(ThemePalette.textPrimary());

        card.add(tLbl, BorderLayout.NORTH);
        card.add(totalBudgetValueLabel, BorderLayout.CENTER);
        card.add(budgetMiniBar, BorderLayout.SOUTH);
        return card;
    }

    private RoundedPanel createRecentTransactionsCard() {
        RoundedPanel card = new RoundedPanel(new BorderLayout(8, 8));
        card.setBackground(ThemePalette.cardBg());
        card.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JLabel title = new JLabel("Recent Transactions");
        title.setFont(ThemePalette.FONT_SUBTITLE);
        title.setForeground(ThemePalette.textPrimary());
        RoundedButton viewAll = new RoundedButton("View All \u2192", ThemePalette.PRIMARY, Color.WHITE);
        viewAll.addActionListener(e -> navigator.accept("Transactions"));
        head.add(title, BorderLayout.WEST);
        head.add(viewAll, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);

        String[] cols = {"Date", "Category", "Type", "Amount", "Description"};
        recentTableModel = new DefaultTableModel(cols, 0) {
            private static final long serialVersionUID = 1L;
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        JTable table = new JTable(recentTableModel);
        ThemePalette.styleTable(table, 30);
        table.setFont(ThemePalette.FONT_SMALL);

        table.getColumnModel().getColumn(2).setCellRenderer(new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean sel, boolean foc, int r, int c) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(t, val, sel, foc, r, c);
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
                if (!sel) {
                    lbl.setForeground("Income".equalsIgnoreCase(String.valueOf(val))
                            ? ThemePalette.INCOME_GREEN : ThemePalette.EXPENSE_RED);
                }
                return lbl;
            }
        });

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(ThemePalette.cardBg());

        recentCardLayout = new CardLayout();
        recentContentPanel = new JPanel(recentCardLayout);
        recentContentPanel.setOpaque(false);

        JLabel emptyLbl = new JLabel("No transactions yet. Start by adding your first income or expense.", SwingConstants.CENTER);
        emptyLbl.setFont(ThemePalette.FONT_BODY);
        emptyLbl.setForeground(ThemePalette.textSecondary());

        recentContentPanel.add(emptyLbl, "EMPTY");
        recentContentPanel.add(scroll, "TABLE");
        card.add(recentContentPanel, BorderLayout.CENTER);
        return card;
    }

    private RoundedPanel createBudgetHealthCard() {
        RoundedPanel card = new RoundedPanel(new BorderLayout(8, 8));
        card.setBackground(ThemePalette.cardBg());
        card.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JLabel title = new JLabel("Monthly Budget Progress");
        title.setFont(ThemePalette.FONT_SUBTITLE);
        title.setForeground(ThemePalette.textPrimary());
        RoundedButton detailsBtn = new RoundedButton("View Details \u2192", ThemePalette.BUDGET_PURPLE, Color.WHITE);
        detailsBtn.addActionListener(e -> navigator.accept("Manage Budgets"));
        head.add(title, BorderLayout.WEST);
        head.add(detailsBtn, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);

        budgetHealthListPanel = new JPanel();
        budgetHealthListPanel.setLayout(new BoxLayout(budgetHealthListPanel, BoxLayout.Y_AXIS));
        budgetHealthListPanel.setOpaque(false);

        JScrollPane scroll = new JScrollPane(budgetHealthListPanel);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(ThemePalette.cardBg());
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    public final void refresh() {
        setBackground(ThemePalette.contentBg());

        String userName = settingsManager.getSettings().getUserName();
        welcomeTitleLabel.setText("Welcome Back, " + userName + "!");
        String monthDisplay = YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM yyyy"));
        welcomeSubLabel.setText("Financial overview for " + monthDisplay + "  •  All values live from JSON");

        HealthScoreResult hs = insightsEngine.calculateHealthScore();
        healthScoreValueLabel.setText(hs.score() + " / 100");
        healthRatingLabel.setText(hs.rating());
        healthRatingLabel.setForeground(hs.score() >= 70 ? ThemePalette.INCOME_GREEN
                : (hs.score() >= 50 ? ThemePalette.WARNING_AMBER : ThemePalette.EXPENSE_RED));

        double totalInc = transactionManager.getTotalIncome();
        double totalExp = transactionManager.getTotalExpenses();
        double balance = transactionManager.getAvailableBalance();

        YearMonth currentMonth = YearMonth.now();
        double totalBudget = budgetManager.getTotalBudgetForMonth(currentMonth);
        double spentBudget = budgetManager.getTotalSpentAgainstBudgets(currentMonth);
        double budgetPct = totalBudget > 0 ? (spentBudget / totalBudget) * 100.0 : 0.0;

        incomeValueLabel.setText(settingsManager.formatCurrency(totalInc));
        expenseValueLabel.setText(settingsManager.formatCurrency(totalExp));
        balanceValueLabel.setText(settingsManager.formatCurrency(balance));
        balanceValueLabel.setForeground(balance >= 0 ? ThemePalette.textPrimary() : ThemePalette.EXPENSE_RED);
        totalBudgetValueLabel.setText(settingsManager.formatCurrency(totalBudget));

        // Sparklines from monthly data
        List<Double> incSeries = new ArrayList<>();
        List<Double> expSeries = new ArrayList<>();
        List<Double> balSeries = new ArrayList<>();
        for (double[] pair : transactionManager.getMonthlyIncomeAndExpenses(6).values()) {
            incSeries.add(pair[0]);
            expSeries.add(pair[1]);
            balSeries.add(pair[0] - pair[1]);
        }
        incomeSpark.setData(incSeries, ThemePalette.INCOME_GREEN);
        expenseSpark.setData(expSeries, ThemePalette.EXPENSE_RED);
        balanceSpark.setData(balSeries, ThemePalette.BALANCE_BLUE);

        Color barCol = budgetPct > 100 ? ThemePalette.EXPENSE_RED
                : (budgetPct >= 75 ? ThemePalette.WARNING_AMBER : ThemePalette.BUDGET_PURPLE);
        budgetMiniBar.setProgress(budgetPct, barCol);

        budgetSpentRing.setProgress(budgetPct, barCol);
        budgetSpentSubLabel.setText(settingsManager.formatCurrency(spentBudget) + " / " + settingsManager.formatCurrency(totalBudget));

        double savingsRate = insightsEngine.getSavingsRatePercentage();
        savingsRateValueLabel.setText(String.format("%.1f%%", savingsRate));
        savingsRateValueLabel.setForeground(savingsRate >= 0 ? ThemePalette.INCOME_GREEN : ThemePalette.EXPENSE_RED);
        savingsAmountSubLabel.setText(settingsManager.formatCurrency(balance) + " net saved");

        topCategoryValueLabel.setText(insightsEngine.getHighestSpendingCategory());

        pieChartPanel.setPieData(transactionManager.getExpenseByCategory());
        barChartPanel.setMonthlyData(transactionManager.getMonthlyIncomeAndExpenses(6));

        // Smart Insights
        insightsListPanel.removeAll();
        List<String> insights = insightsEngine.generateInsights();
        int maxIns = Math.min(3, insights.size());
        for (int i = 0; i < maxIns; i++) {
            JTextArea item = new JTextArea("\u2022 " + insights.get(i));
            item.setFont(new Font("Segoe UI", Font.PLAIN, 11));
            item.setForeground(ThemePalette.textSecondary());
            item.setOpaque(false);
            item.setEditable(false);
            item.setLineWrap(true);
            item.setWrapStyleWord(true);
            insightsListPanel.add(item);
        }
        insightsListPanel.revalidate();
        insightsListPanel.repaint();

        // Upcoming Bills
        List<BillReminder> upcoming = billReminderManager.getUpcomingBills(7);
        if (upcoming.isEmpty()) {
            upcomingBillsLabel.setText("No upcoming bills in the next 7 days.");
        } else {
            BillReminder next = upcoming.get(0);
            upcomingBillsLabel.setText(upcoming.size() + " due soon: " + next.getTitle()
                    + " (" + settingsManager.formatCurrency(next.getAmount()) + ")");
        }

        // Savings Goal
        List<SavingsGoal> goals = savingsGoalManager.getAllGoals();
        if (goals.isEmpty()) {
            savingsGoalSummaryLabel.setText("No savings goals created yet.");
            savingsGoalMiniBar.setProgress(0, ThemePalette.BUDGET_PURPLE);
        } else {
            SavingsGoal firstGoal = goals.get(0);
            double gPct = firstGoal.getCompletionPercentage();
            savingsGoalSummaryLabel.setText(firstGoal.getName() + ": "
                    + settingsManager.formatCurrency(firstGoal.getCurrentAmount())
                    + " / " + settingsManager.formatCurrency(firstGoal.getTargetAmount()));
            savingsGoalMiniBar.setProgress(gPct, gPct >= 100 ? ThemePalette.INCOME_GREEN : ThemePalette.BUDGET_PURPLE);
        }

        // Recent Transactions
        recentTableModel.setRowCount(0);
        List<Transaction> recent = transactionManager.getRecentTransactions(5);
        if (recent.isEmpty()) {
            recentCardLayout.show(recentContentPanel, "EMPTY");
        } else {
            for (Transaction t : recent) {
                recentTableModel.addRow(new Object[]{
                        settingsManager.formatDate(t.getDate()),
                        t.getCategory(),
                        t.getType().getDisplayName(),
                        settingsManager.formatCurrency(t.getAmount()),
                        t.getDescription()
                });
            }
            recentCardLayout.show(recentContentPanel, "TABLE");
        }

        // Monthly Budget Progress
        budgetHealthListPanel.removeAll();
        List<Budget> budgets = budgetManager.getBudgetsForMonth(currentMonth);
        if (budgets.isEmpty()) {
            JTextArea empty = new JTextArea("Create your first budget to start tracking your spending.");
            empty.setFont(ThemePalette.FONT_BODY);
            empty.setForeground(ThemePalette.textSecondary());
            empty.setOpaque(false);
            empty.setEditable(false);
            empty.setLineWrap(true);
            empty.setWrapStyleWord(true);
            empty.setBorder(BorderFactory.createEmptyBorder(20, 12, 12, 12));
            budgetHealthListPanel.add(empty);
        } else {
            for (Budget b : budgets) {
                double spent = budgetManager.getSpentAmount(b.getCategory(), currentMonth);
                double pct = budgetManager.getUsagePercentage(b);
                BudgetStatus status = budgetManager.getBudgetStatus(b);

                Color statusColor = switch (status) {
                    case EXCEEDED_100 -> ThemePalette.EXPENSE_RED;
                    case NEAR_LIMIT_90 -> ThemePalette.NEAR_ORANGE;
                    case APPROACHING_75 -> ThemePalette.WARNING_AMBER;
                    default -> ThemePalette.INCOME_GREEN;
                };

                JPanel row = new JPanel(new BorderLayout(10, 4));
                row.setOpaque(false);
                row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));

                ProgressRing ring = new ProgressRing(pct, statusColor);
                JPanel info = new JPanel();
                info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
                info.setOpaque(false);
                JLabel catLbl = new JLabel(b.getCategory() + "  (" + status.getLabel() + ")");
                catLbl.setFont(ThemePalette.FONT_BODY_BOLD);
                catLbl.setForeground(ThemePalette.textPrimary());
                JLabel amtLbl = new JLabel(settingsManager.formatCurrency(spent)
                        + " / " + settingsManager.formatCurrency(b.getLimitAmount()));
                amtLbl.setFont(ThemePalette.FONT_SMALL);
                amtLbl.setForeground(ThemePalette.textSecondary());
                info.add(catLbl);
                info.add(amtLbl);

                row.add(ring, BorderLayout.WEST);
                row.add(info, BorderLayout.CENTER);
                budgetHealthListPanel.add(row);
                budgetHealthListPanel.add(Box.createVerticalStrut(4));
            }
        }
        budgetHealthListPanel.revalidate();
        budgetHealthListPanel.repaint();
        repaint();
    }
}
