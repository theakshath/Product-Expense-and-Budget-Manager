package com.expensemanager.service;

import com.expensemanager.api.MoneyUtil;
import com.expensemanager.entity.*;
import com.expensemanager.manager.FinancialInsightsEngine.HealthScoreResult;
import com.expensemanager.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@Service
public class DashboardService {
    private final TransactionRepository transactionRepository;
    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final BillReminderRepository billRepository;
    private final SavingsGoalRepository goalRepository;
    private final TransactionService transactionService;
    private final BudgetService budgetService;
    private final SettingsService settingsService;
    private final InsightsService insightsService;

    public DashboardService(TransactionRepository transactionRepository,
                            BudgetRepository budgetRepository,
                            CategoryRepository categoryRepository,
                            BillReminderRepository billRepository,
                            SavingsGoalRepository goalRepository,
                            TransactionService transactionService,
                            BudgetService budgetService,
                            SettingsService settingsService,
                            InsightsService insightsService) {
        this.transactionRepository = transactionRepository;
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.billRepository = billRepository;
        this.goalRepository = goalRepository;
        this.transactionService = transactionService;
        this.budgetService = budgetService;
        this.settingsService = settingsService;
        this.insightsService = insightsService;
    }

    @Transactional
    public Map<String, Object> getDashboard(UserEntity user, YearMonth month) {
        UUID userId = user.getId();
        YearMonth targetYm = month != null ? month : YearMonth.now();

        List<TransactionEntity> txs = transactionRepository.findAllByUserIdWithCategory(userId);
        List<BudgetEntity> allBudgets = budgetRepository.findAllByUserIdWithCategory(userId);
        List<BudgetEntity> monthBudgets = budgetRepository.findAllByUserIdAndBudgetMonthWithCategory(userId, targetYm.toString());
        List<BillReminderEntity> bills = billRepository.findAllByUserIdWithCategory(userId);
        List<SavingsGoalEntity> goals = goalRepository.findAllByUserIdOrderByCreatedAtDesc(userId);
        UserSettingsEntity settings = settingsService.getOrCreate(user);

        Map<String, String> colorByCat = new HashMap<>();
        for (CategoryEntity c : categoryRepository.findAllByUserIdOrderByDefaultCategoryDescNameAsc(userId)) {
            colorByCat.put(c.getName(), c.getColorHex());
        }

        BigDecimal totalIncome = transactionService.sumTotalIncome(txs);
        BigDecimal totalExpenses = transactionService.sumTotalExpenses(txs);
        BigDecimal availableBalance = totalIncome.subtract(totalExpenses);

        Map<UUID, BigDecimal> targetMonthSpentByCat = InsightsService.buildSpentByCategory(txs, targetYm);
        Map<UUID, BigDecimal> currentMonthSpentByCat = targetYm.equals(YearMonth.now())
                ? targetMonthSpentByCat
                : InsightsService.buildSpentByCategory(txs, YearMonth.now());

        BigDecimal totalBudget = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal budgetSpent = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        List<Map<String, Object>> budgetProgress = new ArrayList<>();

        for (BudgetEntity b : monthBudgets) {
            BigDecimal limit = b.getLimitAmount().setScale(2, RoundingMode.HALF_UP);
            BigDecimal spent = targetMonthSpentByCat.getOrDefault(b.getCategory().getId(), BigDecimal.ZERO)
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal rem = limit.subtract(spent);
            BigDecimal pct = MoneyUtil.pct(spent, limit);
            totalBudget = totalBudget.add(limit);
            budgetSpent = budgetSpent.add(spent);

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", b.getId().toString());
            item.put("category", b.getCategory().getName());
            item.put("limitAmount", limit);
            item.put("spent", spent);
            item.put("remaining", rem);
            item.put("percentage", pct);
            item.put("status", budgetService.resolveStatus(pct).getLabel());
            budgetProgress.add(item);
        }

        BigDecimal remainingBudget = totalBudget.subtract(budgetSpent);
        BigDecimal budgetUsedPct = MoneyUtil.pct(budgetSpent, totalBudget);
        BigDecimal savingsRate = totalIncome.compareTo(BigDecimal.ZERO) > 0
                ? MoneyUtil.pct(availableBalance, totalIncome)
                : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

        List<Map<String, Object>> categoryExpenses = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : transactionService.expenseByCategory(txs).entrySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("category", e.getKey());
            row.put("amount", e.getValue().setScale(2, RoundingMode.HALF_UP));
            row.put("colorHex", colorByCat.getOrDefault(e.getKey(), "#64748B"));
            categoryExpenses.add(row);
        }

        List<Map<String, Object>> monthlySeries = new ArrayList<>();
        for (Map.Entry<YearMonth, BigDecimal[]> e : transactionService.monthlyIncomeAndExpenses(txs, 6).entrySet()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("month", e.getKey().toString());
            row.put("income", e.getValue()[0]);
            row.put("expense", e.getValue()[1]);
            monthlySeries.add(row);
        }

        List<Map<String, Object>> recentList = new ArrayList<>();
        for (int i = 0; i < Math.min(6, txs.size()); i++) {
            recentList.add(TransactionService.toDto(txs.get(i)));
        }

        LocalDate cutoff = LocalDate.now().plusDays(7);
        List<Map<String, Object>> upcomingBills = new ArrayList<>();
        for (BillReminderEntity bill : bills) {
            if (!bill.isPaid() && !bill.getDueDate().isAfter(cutoff)) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", bill.getId().toString());
                m.put("title", bill.getTitle());
                m.put("amount", bill.getAmount().setScale(2, RoundingMode.HALF_UP));
                m.put("dueDate", bill.getDueDate().toString());
                m.put("overdue", bill.isOverdue());
                upcomingBills.add(m);
            }
        }

        List<Map<String, Object>> goalsList = new ArrayList<>();
        for (SavingsGoalEntity g : goals) {
            goalsList.add(SavingsGoalService.toDto(g));
        }

        HealthScoreResult hs = insightsService.calculateHealthScore(
                txs, allBudgets, monthBudgets, bills, currentMonthSpentByCat);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("currentMonth", targetYm.toString());
        res.put("totalIncome", totalIncome);
        res.put("totalExpenses", totalExpenses);
        res.put("availableBalance", availableBalance);
        res.put("monthlyBudget", totalBudget);
        res.put("budgetSpent", budgetSpent);
        res.put("remainingBudget", remainingBudget);
        res.put("budgetUsedPercentage", budgetUsedPct);
        res.put("savingsRate", savingsRate);
        res.put("topCategory", insightsService.getHighestSpendingCategory(txs));
        res.put("healthScore", Map.of("score", hs.score(), "rating", hs.rating(), "factors", hs.factors()));
        res.put("insights", insightsService.generateInsights(txs, monthBudgets, settings, currentMonthSpentByCat));
        res.put("categoryExpenses", categoryExpenses);
        res.put("monthlySeries", monthlySeries);
        res.put("recentTransactions", recentList);
        res.put("budgetProgress", budgetProgress);
        res.put("upcomingBills", upcomingBills);
        res.put("savingsGoals", goalsList);
        res.put("settings", SettingsService.toDto(settings));
        return res;
    }
}
