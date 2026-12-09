package com.expensemanager.api;

import com.expensemanager.manager.BillReminderManager;
import com.expensemanager.manager.BudgetManager;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final TransactionManager transactionManager;
    private final BudgetManager budgetManager;
    private final CategoryManager categoryManager;
    private final SettingsManager settingsManager;
    private final SavingsGoalManager savingsGoalManager;
    private final BillReminderManager billReminderManager;
    private final FinancialInsightsEngine insightsEngine;

    public DashboardController(TransactionManager transactionManager,
                               BudgetManager budgetManager,
                               CategoryManager categoryManager,
                               SettingsManager settingsManager,
                               SavingsGoalManager savingsGoalManager,
                               BillReminderManager billReminderManager,
                               FinancialInsightsEngine insightsEngine) {
        this.transactionManager = transactionManager;
        this.budgetManager = budgetManager;
        this.categoryManager = categoryManager;
        this.settingsManager = settingsManager;
        this.savingsGoalManager = savingsGoalManager;
        this.billReminderManager = billReminderManager;
        this.insightsEngine = insightsEngine;
    }

    @GetMapping
    public Map<String, Object> getDashboard() {
        BigDecimal totalIncome = BigDecimal.ZERO;
        BigDecimal totalExpenses = BigDecimal.ZERO;
        for (Transaction t : transactionManager.getAllTransactions()) {
            BigDecimal amt = MoneyUtil.of(t.getAmount());
            if (t.getType() == TransactionType.INCOME) {
                totalIncome = totalIncome.add(amt);
            } else {
                totalExpenses = totalExpenses.add(amt);
            }
        }
        BigDecimal availableBalance = totalIncome.subtract(totalExpenses);

        YearMonth nowYm = YearMonth.now();
        List<Budget> monthBudgets = budgetManager.getBudgetsForMonth(nowYm);
        BigDecimal totalBudget = BigDecimal.ZERO;
        BigDecimal budgetSpent = BigDecimal.ZERO;
        List<Map<String, Object>> budgetProgress = new ArrayList<>();

        for (Budget b : monthBudgets) {
            BigDecimal limit = MoneyUtil.of(b.getLimitAmount());
            BigDecimal spent = MoneyUtil.of(budgetManager.getSpentAmount(b.getCategory(), nowYm));
            BigDecimal rem = limit.subtract(spent);
            BigDecimal pct = MoneyUtil.pct(spent, limit);
            totalBudget = totalBudget.add(limit);
            budgetSpent = budgetSpent.add(spent);

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", b.getId());
            item.put("category", b.getCategory());
            item.put("limitAmount", limit);
            item.put("spent", spent);
            item.put("remaining", rem);
            item.put("percentage", pct);
            item.put("status", budgetManager.getBudgetStatus(b).getLabel());
            budgetProgress.add(item);
        }

        BigDecimal remainingBudget = totalBudget.subtract(budgetSpent);
        BigDecimal budgetUsedPct = MoneyUtil.pct(budgetSpent, totalBudget);
        BigDecimal savingsRate = totalIncome.compareTo(BigDecimal.ZERO) > 0
                ? MoneyUtil.pct(availableBalance, totalIncome)
                : BigDecimal.ZERO.setScale(1);

        // Category breakdown
        List<Map<String, Object>> categoryExpenses = new ArrayList<>();
        for (Map.Entry<String, Double> e : transactionManager.getExpenseByCategory().entrySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("category", e.getKey());
            row.put("amount", MoneyUtil.of(e.getValue()));
            row.put("colorHex", categoryManager.getColorHex(e.getKey()));
            categoryExpenses.add(row);
        }

        // Monthly income vs expenses
        List<Map<String, Object>> monthlySeries = new ArrayList<>();
        for (Map.Entry<YearMonth, double[]> e : transactionManager.getMonthlyIncomeAndExpenses(6).entrySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("month", e.getKey().toString());
            row.put("income", MoneyUtil.of(e.getValue()[0]));
            row.put("expense", MoneyUtil.of(e.getValue()[1]));
            monthlySeries.add(row);
        }

        // Recent transactions (up to 6)
        List<Map<String, Object>> recentList = new ArrayList<>();
        for (Transaction t : transactionManager.getRecentTransactions(6)) {
            recentList.add(TransactionController.toDto(t));
        }

        // Upcoming bills (7 days)
        List<Map<String, Object>> upcomingBills = new ArrayList<>();
        for (BillReminder bill : billReminderManager.getUpcomingBills(7)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", bill.getId());
            m.put("title", bill.getTitle());
            m.put("amount", MoneyUtil.of(bill.getAmount()));
            m.put("dueDate", bill.getDueDate().toString());
            m.put("overdue", bill.isOverdue());
            upcomingBills.add(m);
        }

        // Savings goals summary
        List<Map<String, Object>> goalsList = new ArrayList<>();
        for (SavingsGoal g : savingsGoalManager.getAllGoals()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", g.getId());
            m.put("name", g.getName());
            m.put("targetAmount", MoneyUtil.of(g.getTargetAmount()));
            m.put("currentAmount", MoneyUtil.of(g.getCurrentAmount()));
            m.put("remainingAmount", MoneyUtil.of(g.getRemainingAmount()));
            m.put("percentage", MoneyUtil.pct(MoneyUtil.of(g.getCurrentAmount()), MoneyUtil.of(g.getTargetAmount())));
            goalsList.add(m);
        }

        HealthScoreResult hs = insightsEngine.calculateHealthScore();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("currentMonth", nowYm.toString());
        res.put("totalIncome", totalIncome);
        res.put("totalExpenses", totalExpenses);
        res.put("availableBalance", availableBalance);
        res.put("monthlyBudget", totalBudget);
        res.put("budgetSpent", budgetSpent);
        res.put("remainingBudget", remainingBudget);
        res.put("budgetUsedPercentage", budgetUsedPct);
        res.put("savingsRate", savingsRate);
        res.put("topCategory", insightsEngine.getHighestSpendingCategory());
        res.put("healthScore", Map.of("score", hs.score(), "rating", hs.rating(), "factors", hs.factors()));
        res.put("insights", insightsEngine.generateInsights());
        res.put("categoryExpenses", categoryExpenses);
        res.put("monthlySeries", monthlySeries);
        res.put("recentTransactions", recentList);
        res.put("budgetProgress", budgetProgress);
        res.put("upcomingBills", upcomingBills);
        res.put("savingsGoals", goalsList);
        res.put("settings", settingsManager.getSettings());
        return res;
    }
}
