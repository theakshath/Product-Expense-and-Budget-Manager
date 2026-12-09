package com.expensemanager.manager;

import com.expensemanager.manager.BudgetManager.BudgetStatus;
import com.expensemanager.model.Budget;
import com.expensemanager.model.Transaction;
import com.expensemanager.model.Transaction.TransactionType;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Rule-based financial intelligence engine computing insights, spending estimates,
 * anomaly alerts, and a transparent Financial Health Score from actual JSON records.
 */
public class FinancialInsightsEngine {
    public record HealthScoreResult(int score, String rating, List<String> factors) {
    }

    private final TransactionManager transactionManager;
    private final BudgetManager budgetManager;
    private final BillReminderManager billReminderManager;
    private final SettingsManager settingsManager;

    public FinancialInsightsEngine(TransactionManager transactionManager,
                                   BudgetManager budgetManager,
                                   BillReminderManager billReminderManager,
                                   SettingsManager settingsManager) {
        this.transactionManager = transactionManager;
        this.budgetManager = budgetManager;
        this.billReminderManager = billReminderManager;
        this.settingsManager = settingsManager;
    }

    public double getSavingsRatePercentage() {
        double inc = transactionManager.getTotalIncome();
        double exp = transactionManager.getTotalExpenses();
        if (inc <= 0) {
            return 0.0;
        }
        return ((inc - exp) / inc) * 100.0;
    }

    public String getHighestSpendingCategory() {
        Map<String, Double> byCat = transactionManager.getExpenseByCategory();
        String topCat = null;
        double topVal = 0.0;
        for (Map.Entry<String, Double> e : byCat.entrySet()) {
            if (e.getValue() > topVal) {
                topVal = e.getValue();
                topCat = e.getKey();
            }
        }
        return topCat == null ? "None" : topCat;
    }

    public List<String> generateInsights() {
        List<String> insights = new ArrayList<>();
        if (transactionManager.getAllTransactions().isEmpty()) {
            insights.add("Add income and expense transactions to unlock personalized financial insights.");
            return insights;
        }

        YearMonth nowYm = YearMonth.now();
        YearMonth prevYm = nowYm.minusMonths(1);

        // 1. Savings rate insight
        double inc = transactionManager.getTotalIncome();
        double exp = transactionManager.getTotalExpenses();
        if (inc > 0) {
            double rate = getSavingsRatePercentage();
            if (rate >= 20.0) {
                insights.add(String.format("Strong savings rate: you are saving %.1f%% of your total income.", rate));
            } else if (rate >= 0.0) {
                insights.add(String.format("Savings rate is %.1f%%. Aiming for 20%%+ strengthens financial resilience.", rate));
            } else {
                insights.add("Expenses exceed total income. Review discretionary categories to restore positive cashflow.");
            }
        } else if (exp > 0) {
            insights.add("Expenses recorded without income entries yet. Record your income to track savings rate.");
        }

        // 2. Highest spending category
        String topCat = getHighestSpendingCategory();
        if (!"None".equals(topCat)) {
            double topAmt = transactionManager.getExpenseByCategory().getOrDefault(topCat, 0.0);
            insights.add("Highest spending category: " + topCat + " (" + settingsManager.formatCurrency(topAmt) + ").");
        }

        // 3. Month-over-month comparison
        double thisMonthExp = transactionManager.getExpensesForMonth(nowYm);
        double prevMonthExp = transactionManager.getExpensesForMonth(prevYm);
        if (prevMonthExp > 0 && thisMonthExp > 0) {
            double diffPct = ((thisMonthExp - prevMonthExp) / prevMonthExp) * 100.0;
            if (diffPct > 5.0) {
                insights.add(String.format("Spending this month is %.1f%% higher than last month.", diffPct));
            } else if (diffPct < -5.0) {
                insights.add(String.format("Spending this month is %.1f%% lower than last month.", Math.abs(diffPct)));
            }
        }

        // 4. Exceeded budgets
        List<String> exceeded = new ArrayList<>();
        for (Budget b : budgetManager.getBudgetsForMonth(nowYm)) {
            if (budgetManager.getBudgetStatus(b) == BudgetStatus.EXCEEDED_100) {
                exceeded.add(b.getCategory());
            }
        }
        if (!exceeded.isEmpty()) {
            insights.add("Budget exceeded in: " + String.join(", ", exceeded) + ".");
        }

        // 5. Estimated end-of-month spending (explicitly labeled as estimate)
        int dayOfMonth = LocalDate.now().getDayOfMonth();
        int daysInMonth = nowYm.lengthOfMonth();
        if (thisMonthExp > 0 && dayOfMonth > 0) {
            double projected = (thisMonthExp / dayOfMonth) * daysInMonth;
            insights.add("Estimated month-end spending (based on current daily pace, not guaranteed): "
                    + settingsManager.formatCurrency(projected) + ".");
        }

        // 6. Unusual spending alert vs historical category average
        Map<String, List<Double>> catAmounts = new HashMap<>();
        for (Transaction t : transactionManager.getAllTransactions()) {
            if (t.getType() == TransactionType.EXPENSE) {
                catAmounts.computeIfAbsent(t.getCategory(), k -> new ArrayList<>()).add(t.getAmount());
            }
        }
        for (Map.Entry<String, List<Double>> e : catAmounts.entrySet()) {
            List<Double> vals = e.getValue();
            if (vals.size() >= 3) {
                double avg = vals.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
                double max = vals.stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
                if (avg > 0 && max > avg * 2.0) {
                    insights.add("Unusual spike detected in " + e.getKey() + ": a transaction of "
                            + settingsManager.formatCurrency(max) + " is over 2x your historical average.");
                    break;
                }
            }
        }

        return insights;
    }

    public HealthScoreResult calculateHealthScore() {
        List<String> factors = new ArrayList<>();
        if (transactionManager.getAllTransactions().isEmpty() && budgetManager.getAllBudgets().isEmpty()) {
            factors.add("No financial records yet. Add transactions and budgets to compute your score.");
            return new HealthScoreResult(0, "No Data", factors);
        }

        int score = 0;

        // Factor 1: Savings Rate (up to 40 pts)
        double inc = transactionManager.getTotalIncome();
        double rate = getSavingsRatePercentage();
        int savingsPts = 0;
        if (inc > 0) {
            if (rate >= 30) savingsPts = 40;
            else if (rate >= 20) savingsPts = 32;
            else if (rate >= 10) savingsPts = 22;
            else if (rate >= 0) savingsPts = 12;
        }
        score += savingsPts;
        factors.add(String.format("Savings Rate (%s): %d / 40 pts",
                inc > 0 ? String.format("%.1f%%", rate) : "No income", savingsPts));

        // Factor 2: Budget Adherence (up to 30 pts)
        YearMonth nowYm = YearMonth.now();
        List<Budget> budgets = budgetManager.getBudgetsForMonth(nowYm);
        int budgetPts = 0;
        if (budgets.isEmpty()) {
            budgetPts = 15;
            factors.add("Budget Adherence (No monthly budgets set): 15 / 30 pts");
        } else {
            long exceededCount = budgets.stream()
                    .filter(b -> budgetManager.getBudgetStatus(b) == BudgetStatus.EXCEEDED_100)
                    .count();
            if (exceededCount == 0) {
                budgetPts = 30;
            } else {
                budgetPts = Math.max(0, 30 - (int) exceededCount * 10);
            }
            factors.add(String.format("Budget Adherence (%d exceeded of %d): %d / 30 pts",
                    exceededCount, budgets.size(), budgetPts));
        }
        score += budgetPts;

        // Factor 3: Positive Net Balance (up to 15 pts)
        double bal = transactionManager.getAvailableBalance();
        int balPts = bal > 0 ? 15 : (bal == 0 ? 8 : 0);
        score += balPts;
        factors.add(String.format("Net Cashflow Balance: %d / 15 pts", balPts));

        // Factor 4: Overdue Bills (up to 15 pts)
        long overdue = billReminderManager.getPendingBills().stream()
                .filter(b -> b.isOverdue())
                .count();
        int billPts = overdue == 0 ? 15 : Math.max(0, 15 - (int) overdue * 5);
        score += billPts;
        factors.add(String.format("Bill Punctuality (%d overdue): %d / 15 pts", overdue, billPts));

        String rating = score >= 85 ? "Excellent"
                : (score >= 70 ? "Good"
                : (score >= 50 ? "Fair" : "Needs Attention"));
        return new HealthScoreResult(score, rating, factors);
    }
}
