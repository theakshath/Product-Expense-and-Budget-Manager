package com.expensemanager.manager;

import com.expensemanager.model.Budget;
import com.expensemanager.model.Transaction;
import com.expensemanager.model.Transaction.TransactionType;
import com.expensemanager.storage.JsonStorage;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages monthly category budgets, spending calculations, and threshold warnings.
 */
public class BudgetManager {
    public enum BudgetStatus {
        HEALTHY("Healthy"),
        APPROACHING_75("Approaching limit"),
        NEAR_LIMIT_90("Near limit"),
        EXCEEDED_100("Exceeded");

        private final String label;

        BudgetStatus(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private static final String FILE_NAME = "budgets.json";
    private final List<Budget> budgets = new ArrayList<>();
    private final List<DataChangeListener> listeners = new ArrayList<>();
    private final TransactionManager transactionManager;

    public BudgetManager(TransactionManager transactionManager) {
        this.transactionManager = transactionManager;
        load();
    }

    public void addListener(DataChangeListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    private void notifyListeners() {
        for (DataChangeListener listener : listeners) {
            listener.onDataChanged();
        }
    }

    public final void load() {
        budgets.clear();
        List<Map<String, Object>> rows = JsonStorage.loadObjectList(FILE_NAME);
        for (Map<String, Object> row : rows) {
            String id = JsonStorage.asString(row.get("id"), "");
            String category = JsonStorage.asString(row.get("category"), "Others");
            YearMonth month = parseMonth(JsonStorage.asString(row.get("month"), YearMonth.now().toString()));
            double limit = JsonStorage.asDouble(row.get("limitAmount"), 0.0);
            LocalDateTime createdAt = parseDateTime(JsonStorage.asString(row.get("createdAt"), null));
            budgets.add(new Budget(id, category, month, limit, createdAt));
        }
    }

    public void save() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Budget b : budgets) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", b.getId());
            map.put("category", b.getCategory());
            map.put("month", b.getMonth().toString());
            map.put("limitAmount", b.getLimitAmount());
            map.put("createdAt", b.getCreatedAt().toString());
            rows.add(map);
        }
        try {
            JsonStorage.saveObjectList(FILE_NAME, rows);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save budgets: " + e.getMessage(), e);
        }
    }

    public void setOrUpdateBudget(String category, YearMonth month, double limitAmount) {
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Category cannot be empty.");
        }
        if (limitAmount <= 0) {
            throw new IllegalArgumentException("Budget limit must be greater than zero.");
        }
        YearMonth targetMonth = (month == null) ? YearMonth.now() : month;
        for (Budget b : budgets) {
            if (b.getCategory().equalsIgnoreCase(category.trim()) && b.getMonth().equals(targetMonth)) {
                b.setLimitAmount(limitAmount);
                save();
                notifyListeners();
                return;
            }
        }
        budgets.add(new Budget(category.trim(), targetMonth, limitAmount));
        save();
        notifyListeners();
    }

    public boolean updateBudget(String id, String category, YearMonth month, double limitAmount) {
        if (limitAmount <= 0) {
            throw new IllegalArgumentException("Budget limit must be greater than zero.");
        }
        for (Budget b : budgets) {
            if (b.getId().equals(id)) {
                b.setCategory(category);
                b.setMonth(month);
                b.setLimitAmount(limitAmount);
                save();
                notifyListeners();
                return true;
            }
        }
        return false;
    }

    public boolean deleteBudget(String id) {
        boolean removed = budgets.removeIf(b -> b.getId().equals(id));
        if (removed) {
            save();
            notifyListeners();
        }
        return removed;
    }

    public List<Budget> getBudgetsForMonth(YearMonth month) {
        YearMonth target = (month == null) ? YearMonth.now() : month;
        List<Budget> result = new ArrayList<>();
        for (Budget b : budgets) {
            if (b.getMonth().equals(target)) {
                result.add(b);
            }
        }
        return result;
    }

    public List<Budget> getAllBudgets() {
        return new ArrayList<>(budgets);
    }

    public double getTotalBudgetForMonth(YearMonth month) {
        return getBudgetsForMonth(month).stream()
                .mapToDouble(Budget::getLimitAmount)
                .sum();
    }

    public double getTotalSpentAgainstBudgets(YearMonth month) {
        double total = 0.0;
        for (Budget b : getBudgetsForMonth(month)) {
            total += getSpentAmount(b.getCategory(), month);
        }
        return total;
    }

    /**
     * Overloaded method: gets spent amount for a category in the current month.
     */
    public double getSpentAmount(String category) {
        return getSpentAmount(category, YearMonth.now());
    }

    /**
     * Overloaded method: gets spent amount for a category in a specific month.
     */
    public double getSpentAmount(String category, YearMonth month) {
        YearMonth target = (month == null) ? YearMonth.now() : month;
        double sum = 0.0;
        for (Transaction t : transactionManager.getAllTransactions()) {
            if (t.getType() == TransactionType.EXPENSE
                    && t.getCategory().equalsIgnoreCase(category)
                    && YearMonth.from(t.getDate()).equals(target)) {
                sum += t.getAmount();
            }
        }
        return sum;
    }

    public double getUsagePercentage(Budget budget) {
        if (budget == null || budget.getLimitAmount() <= 0) {
            return 0.0;
        }
        double spent = getSpentAmount(budget.getCategory(), budget.getMonth());
        return (spent / budget.getLimitAmount()) * 100.0;
    }

    public BudgetStatus getBudgetStatus(Budget budget) {
        double pct = getUsagePercentage(budget);
        if (pct > 100.0) {
            return BudgetStatus.EXCEEDED_100;
        }
        if (pct >= 90.0) {
            return BudgetStatus.NEAR_LIMIT_90;
        }
        if (pct >= 75.0) {
            return BudgetStatus.APPROACHING_75;
        }
        return BudgetStatus.HEALTHY;
    }

    public int countByCategory(String categoryName) {
        int count = 0;
        for (Budget b : budgets) {
            if (b.getCategory().equalsIgnoreCase(categoryName)) {
                count++;
            }
        }
        return count;
    }

    public void renameCategoryInBudgets(String oldName, String newName) {
        boolean changed = false;
        for (Budget b : budgets) {
            if (b.getCategory().equalsIgnoreCase(oldName)) {
                b.setCategory(newName);
                changed = true;
            }
        }
        if (changed) {
            save();
            notifyListeners();
        }
    }

    private YearMonth parseMonth(String raw) {
        try {
            return YearMonth.parse(raw);
        } catch (Exception e) {
            return YearMonth.now();
        }
    }

    private LocalDateTime parseDateTime(String raw) {
        if (raw == null || raw.isBlank()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(raw);
        } catch (Exception e) {
            return LocalDateTime.now();
        }
    }
}
