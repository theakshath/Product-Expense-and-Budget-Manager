package com.expensemanager.service;

import com.expensemanager.api.MoneyUtil;
import com.expensemanager.dto.DomainDtos.BudgetRequest;
import com.expensemanager.entity.BudgetEntity;
import com.expensemanager.entity.CategoryEntity;
import com.expensemanager.entity.UserEntity;
import com.expensemanager.exception.ResourceNotFoundException;
import com.expensemanager.manager.BudgetManager.BudgetStatus;
import com.expensemanager.model.Transaction.TransactionType;
import com.expensemanager.repository.BudgetRepository;
import com.expensemanager.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.*;

@Service
public class BudgetService {
    private final BudgetRepository budgetRepository;
    private final TransactionRepository transactionRepository;
    private final CategoryService categoryService;

    public BudgetService(BudgetRepository budgetRepository,
                         TransactionRepository transactionRepository,
                         CategoryService categoryService) {
        this.budgetRepository = budgetRepository;
        this.transactionRepository = transactionRepository;
        this.categoryService = categoryService;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listForMonth(UUID userId, YearMonth ym) {
        List<BudgetEntity> budgets = budgetRepository.findAllByUserIdAndBudgetMonthWithCategory(userId, ym.toString());
        Map<UUID, BigDecimal> spentByCat = budgets.isEmpty()
                ? Map.of()
                : InsightsService.buildSpentByCategory(transactionRepository.findAllByUserIdWithCategory(userId), ym);

        BigDecimal totalBudget = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalSpent = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        List<Map<String, Object>> items = new ArrayList<>();

        for (BudgetEntity b : budgets) {
            BigDecimal limit = b.getLimitAmount().setScale(2, RoundingMode.HALF_UP);
            BigDecimal spent = spentByCat.getOrDefault(b.getCategory().getId(), BigDecimal.ZERO)
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal remaining = limit.subtract(spent);
            BigDecimal pct = MoneyUtil.pct(spent, limit);

            totalBudget = totalBudget.add(limit);
            totalSpent = totalSpent.add(spent);

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", b.getId().toString());
            m.put("category", b.getCategory().getName());
            m.put("categoryId", b.getCategory().getId().toString());
            m.put("month", b.getBudgetMonth());
            m.put("limitAmount", limit);
            m.put("spent", spent);
            m.put("remaining", remaining);
            m.put("percentage", pct);
            m.put("status", resolveStatus(pct).getLabel());
            items.add(m);
        }

        return Map.of(
                "month", ym.toString(),
                "totalBudget", totalBudget,
                "totalSpent", totalSpent,
                "remainingBudget", totalBudget.subtract(totalSpent),
                "items", items
        );
    }

    @Transactional
    public Map<String, Object> createOrUpdate(UserEntity user, BudgetRequest req) {
        YearMonth ym = (req.month() != null && !req.month().isBlank())
                ? YearMonth.parse(req.month().trim())
                : YearMonth.now();
        CategoryEntity category = categoryService.resolveOrCreate(user, req.category(), "EXPENSE");

        BudgetEntity budget = budgetRepository
                .findByUserIdAndCategoryIdAndBudgetMonth(user.getId(), category.getId(), ym.toString())
                .orElseGet(() -> {
                    BudgetEntity b = new BudgetEntity();
                    b.setUser(user);
                    b.setCategory(category);
                    b.setBudgetMonth(ym.toString());
                    return b;
                });

        budget.setLimitAmount(req.limitAmount().setScale(2, RoundingMode.HALF_UP));
        budgetRepository.save(budget);
        return listForMonth(user.getId(), ym);
    }

    @Transactional
    public Map<String, Object> update(UserEntity user, UUID id, BudgetRequest req) {
        BudgetEntity existing = budgetRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found."));

        YearMonth ym = (req.month() != null && !req.month().isBlank())
                ? YearMonth.parse(req.month().trim())
                : YearMonth.parse(existing.getBudgetMonth());
        CategoryEntity category = categoryService.resolveOrCreate(user, req.category(), "EXPENSE");

        existing.setCategory(category);
        existing.setBudgetMonth(ym.toString());
        existing.setLimitAmount(req.limitAmount().setScale(2, RoundingMode.HALF_UP));
        budgetRepository.save(existing);
        return listForMonth(user.getId(), ym);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        BudgetEntity existing = budgetRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found."));
        budgetRepository.delete(existing);
    }

    @Transactional(readOnly = true)
    public BigDecimal getSpentAmount(UUID userId, UUID categoryId, YearMonth ym) {
        BigDecimal sum = transactionRepository.sumAmountByUserAndTypeAndCategoryBetween(
                userId, TransactionType.EXPENSE, categoryId, ym.atDay(1), ym.atEndOfMonth()
        );
        return sum == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : sum.setScale(2, RoundingMode.HALF_UP);
    }

    public BudgetStatus resolveStatus(BigDecimal pct) {
        double val = pct.doubleValue();
        if (val > 100.0) return BudgetStatus.EXCEEDED_100;
        if (val >= 90.0) return BudgetStatus.NEAR_LIMIT_90;
        if (val >= 75.0) return BudgetStatus.APPROACHING_75;
        return BudgetStatus.HEALTHY;
    }
}
