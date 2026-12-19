package com.expensemanager.service;

import com.expensemanager.api.MoneyUtil;
import com.expensemanager.entity.BillReminderEntity;
import com.expensemanager.entity.BudgetEntity;
import com.expensemanager.entity.TransactionEntity;
import com.expensemanager.entity.UserSettingsEntity;
import com.expensemanager.manager.BudgetManager.BudgetStatus;
import com.expensemanager.manager.FinancialInsightsEngine.HealthScoreResult;
import com.expensemanager.model.Transaction.TransactionType;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@Service
public class InsightsService {
    private final TransactionService transactionService;
    private final BudgetService budgetService;

    public InsightsService(TransactionService transactionService, BudgetService budgetService) {
        this.transactionService = transactionService;
        this.budgetService = budgetService;
    }

    public String getHighestSpendingCategory(List<TransactionEntity> txs) {
        Map<String, BigDecimal> byCat = transactionService.expenseByCategory(txs);
        String topCat = null;
        BigDecimal topVal = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> e : byCat.entrySet()) {
            if (e.getValue().compareTo(topVal) > 0) {
                topVal = e.getValue();
                topCat = e.getKey();
            }
        }
        return topCat == null ? "None" : topCat;
    }

    public List<String> generateInsights(UUID userId,
                                         List<TransactionEntity> txs,
                                         List<BudgetEntity> monthBudgets,
                                         UserSettingsEntity settings) {
        return generateInsights(txs, monthBudgets, settings, buildSpentByCategory(txs, YearMonth.now()));
    }

    public List<String> generateInsights(List<TransactionEntity> txs,
                                         List<BudgetEntity> monthBudgets,
                                         UserSettingsEntity settings,
                                         Map<UUID, BigDecimal> monthSpentByCat) {
        List<String> insights = new ArrayList<>();
        if (txs.isEmpty()) {
            insights.add("Add income and expense transactions to unlock personalized financial insights.");
            return insights;
        }

        YearMonth nowYm = YearMonth.now();
        YearMonth prevYm = nowYm.minusMonths(1);

        double inc = transactionService.sumTotalIncome(txs).doubleValue();
        double exp = transactionService.sumTotalExpenses(txs).doubleValue();
        if (inc > 0) {
            double rate = ((inc - exp) / inc) * 100.0;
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

        String topCat = getHighestSpendingCategory(txs);
        if (!"None".equals(topCat)) {
            double topAmt = transactionService.expenseByCategory(txs).getOrDefault(topCat, BigDecimal.ZERO).doubleValue();
            insights.add("Highest spending category: " + topCat + " (" + SettingsService.formatCurrency(settings, topAmt) + ").");
        }

        double thisMonthExp = transactionService.sumExpensesForMonth(txs, nowYm).doubleValue();
        double prevMonthExp = transactionService.sumExpensesForMonth(txs, prevYm).doubleValue();
        if (prevMonthExp > 0 && thisMonthExp > 0) {
            double diffPct = ((thisMonthExp - prevMonthExp) / prevMonthExp) * 100.0;
            if (diffPct > 5.0) {
                insights.add(String.format("Spending this month is %.1f%% higher than last month.", diffPct));
            } else if (diffPct < -5.0) {
                insights.add(String.format("Spending this month is %.1f%% lower than last month.", Math.abs(diffPct)));
            }
        }

        List<String> exceeded = new ArrayList<>();
        for (BudgetEntity b : monthBudgets) {
            BigDecimal spent = monthSpentByCat.getOrDefault(b.getCategory().getId(), BigDecimal.ZERO);
            BigDecimal pct = MoneyUtil.pct(spent, b.getLimitAmount());
            if (budgetService.resolveStatus(pct) == BudgetStatus.EXCEEDED_100) {
                exceeded.add(b.getCategory().getName());
            }
        }
        if (!exceeded.isEmpty()) {
            insights.add("Budget exceeded in: " + String.join(", ", exceeded) + ".");
        }

        int dayOfMonth = LocalDate.now().getDayOfMonth();
        int daysInMonth = nowYm.lengthOfMonth();
        if (thisMonthExp > 0 && dayOfMonth > 0) {
            double projected = (thisMonthExp / dayOfMonth) * daysInMonth;
            insights.add("Estimated month-end spending (based on current daily pace, not guaranteed): "
                    + SettingsService.formatCurrency(settings, projected) + ".");
        }

        Map<String, List<Double>> catAmounts = new HashMap<>();
        for (TransactionEntity t : txs) {
            if (t.getType() == TransactionType.EXPENSE) {
                catAmounts.computeIfAbsent(t.getCategory().getName(), k -> new ArrayList<>())
                        .add(t.getAmount().doubleValue());
            }
        }
        for (Map.Entry<String, List<Double>> e : catAmounts.entrySet()) {
            List<Double> vals = e.getValue();
            if (vals.size() >= 3) {
                double avg = vals.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
                double max = vals.stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
                if (avg > 0 && max > avg * 2.0) {
                    insights.add("Unusual spike detected in " + e.getKey() + ": a transaction of "
                            + SettingsService.formatCurrency(settings, max) + " is over 2x your historical average.");
                    break;
                }
            }
        }
        return insights;
    }

    public HealthScoreResult calculateHealthScore(UUID userId,
                                                  List<TransactionEntity> txs,
                                                  List<BudgetEntity> allBudgets,
                                                  List<BudgetEntity> monthBudgets,
                                                  List<BillReminderEntity> bills) {
        return calculateHealthScore(txs, allBudgets, monthBudgets, bills, buildSpentByCategory(txs, YearMonth.now()));
    }

    public HealthScoreResult calculateHealthScore(List<TransactionEntity> txs,
                                                  List<BudgetEntity> allBudgets,
                                                  List<BudgetEntity> monthBudgets,
                                                  List<BillReminderEntity> bills,
                                                  Map<UUID, BigDecimal> monthSpentByCat) {
        List<String> factors = new ArrayList<>();
        if (txs.isEmpty() && allBudgets.isEmpty()) {
            factors.add("No financial records yet. Add transactions and budgets to compute your score.");
            return new HealthScoreResult(0, "No Data", factors);
        }

        int score = 0;
        double inc = transactionService.sumTotalIncome(txs).doubleValue();
        double exp = transactionService.sumTotalExpenses(txs).doubleValue();
        double rate = inc > 0 ? ((inc - exp) / inc) * 100.0 : 0.0;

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

        int budgetPts;
        if (monthBudgets.isEmpty()) {
            budgetPts = 15;
            factors.add("Budget Adherence (No monthly budgets set): 15 / 30 pts");
        } else {
            long exceededCount = monthBudgets.stream().filter(b -> {
                BigDecimal spent = monthSpentByCat.getOrDefault(b.getCategory().getId(), BigDecimal.ZERO);
                return budgetService.resolveStatus(MoneyUtil.pct(spent, b.getLimitAmount())) == BudgetStatus.EXCEEDED_100;
            }).count();
            budgetPts = exceededCount == 0 ? 30 : Math.max(0, 30 - (int) exceededCount * 10);
            factors.add(String.format("Budget Adherence (%d exceeded of %d): %d / 30 pts",
                    exceededCount, monthBudgets.size(), budgetPts));
        }
        score += budgetPts;

        double bal = inc - exp;
        int balPts = bal > 0 ? 15 : (bal == 0 ? 8 : 0);
        score += balPts;
        factors.add(String.format("Net Cashflow Balance: %d / 15 pts", balPts));

        long overdue = bills.stream().filter(b -> !b.isPaid() && b.isOverdue()).count();
        int billPts = overdue == 0 ? 15 : Math.max(0, 15 - (int) overdue * 5);
        score += billPts;
        factors.add(String.format("Bill Punctuality (%d overdue): %d / 15 pts", overdue, billPts));

        String rating = score >= 85 ? "Excellent"
                : (score >= 70 ? "Good"
                : (score >= 50 ? "Fair" : "Needs Attention"));
        return new HealthScoreResult(score, rating, factors);
    }

    public static Map<UUID, BigDecimal> buildSpentByCategory(List<TransactionEntity> txs, YearMonth ym) {
        Map<UUID, BigDecimal> map = new HashMap<>();
        for (TransactionEntity t : txs) {
            if (t.getType() == TransactionType.EXPENSE && YearMonth.from(t.getTxDate()).equals(ym)) {
                map.merge(t.getCategory().getId(), t.getAmount(), BigDecimal::add);
            }
        }
        return map;
    }
}
