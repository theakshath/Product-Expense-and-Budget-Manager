package com.expensemanager.manager;

import com.expensemanager.model.Transaction;
import com.expensemanager.model.Transaction.TransactionType;
import com.expensemanager.storage.JsonStorage;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Manages all personal income and expense transactions, filtering, sorting, and analytics.
 */
public class TransactionManager {
    private static final String FILE_NAME = "transactions.json";
    private final List<Transaction> transactions = new ArrayList<>();
    private final List<DataChangeListener> listeners = new ArrayList<>();

    public TransactionManager() {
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
        transactions.clear();
        List<Map<String, Object>> rows = JsonStorage.loadObjectList(FILE_NAME);
        for (Map<String, Object> row : rows) {
            String id = JsonStorage.asString(row.get("id"), "");
            LocalDate date = parseDate(JsonStorage.asString(row.get("date"), LocalDate.now().toString()));
            TransactionType type = TransactionType.fromString(JsonStorage.asString(row.get("type"), "EXPENSE"));
            String category = JsonStorage.asString(row.get("category"), "Others");
            String paymentMethod = JsonStorage.asString(row.get("paymentMethod"), "Cash");
            double amount = JsonStorage.asDouble(row.get("amount"), 0.0);
            String description = JsonStorage.asString(row.get("description"), "");
            LocalDateTime createdAt = parseDateTime(JsonStorage.asString(row.get("createdAt"), null));
            transactions.add(new Transaction(id, date, type, category, paymentMethod, amount, description, createdAt));
        }
    }

    public void save() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Transaction t : transactions) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", t.getId());
            map.put("date", t.getDate().toString());
            map.put("type", t.getType().name());
            map.put("category", t.getCategory());
            map.put("paymentMethod", t.getPaymentMethod());
            map.put("amount", t.getAmount());
            map.put("description", t.getDescription());
            map.put("createdAt", t.getCreatedAt().toString());
            rows.add(map);
        }
        try {
            JsonStorage.saveObjectList(FILE_NAME, rows);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save transactions: " + e.getMessage(), e);
        }
    }

    public void addTransaction(Transaction transaction) {
        if (transaction == null) {
            throw new IllegalArgumentException("Transaction cannot be null.");
        }
        if (transaction.getAmount() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        transactions.add(transaction);
        save();
        notifyListeners();
    }

    public boolean updateTransaction(Transaction updated) {
        if (updated == null || updated.getAmount() <= 0) {
            throw new IllegalArgumentException("Invalid transaction data.");
        }
        for (int i = 0; i < transactions.size(); i++) {
            if (transactions.get(i).getId().equals(updated.getId())) {
                transactions.set(i, updated);
                save();
                notifyListeners();
                return true;
            }
        }
        return false;
    }

    public boolean deleteTransaction(String id) {
        boolean removed = transactions.removeIf(t -> t.getId().equals(id));
        if (removed) {
            save();
            notifyListeners();
        }
        return removed;
    }

    public List<Transaction> getAllTransactions() {
        List<Transaction> copy = new ArrayList<>(transactions);
        copy.sort(Comparator.comparing(Transaction::getDate).reversed()
                .thenComparing(Transaction::getCreatedAt).reversed());
        return copy;
    }

    public List<Transaction> getRecentTransactions(int limit) {
        List<Transaction> all = getAllTransactions();
        if (all.size() <= limit) {
            return all;
        }
        return new ArrayList<>(all.subList(0, limit));
    }

    public List<Transaction> searchAndFilter(String query, TransactionType typeFilter,
                                             String categoryFilter, LocalDate fromDate,
                                             LocalDate toDate, String sortBy) {
        String q = (query == null) ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<Transaction> result = new ArrayList<>();
        for (Transaction t : transactions) {
            if (typeFilter != null && t.getType() != typeFilter) {
                continue;
            }
            if (categoryFilter != null && !categoryFilter.equalsIgnoreCase("All")
                    && !t.getCategory().equalsIgnoreCase(categoryFilter)) {
                continue;
            }
            if (fromDate != null && t.getDate().isBefore(fromDate)) {
                continue;
            }
            if (toDate != null && t.getDate().isAfter(toDate)) {
                continue;
            }
            if (!q.isEmpty()) {
                boolean matches = t.getDescription().toLowerCase(Locale.ROOT).contains(q)
                        || t.getCategory().toLowerCase(Locale.ROOT).contains(q)
                        || t.getDate().toString().contains(q)
                        || t.getType().getDisplayName().toLowerCase(Locale.ROOT).contains(q);
                if (!matches) {
                    continue;
                }
            }
            result.add(t);
        }

        if ("Date (Oldest)".equals(sortBy)) {
            result.sort(Comparator.comparing(Transaction::getDate));
        } else if ("Amount (High-Low)".equals(sortBy)) {
            result.sort(Comparator.comparingDouble(Transaction::getAmount).reversed());
        } else if ("Amount (Low-High)".equals(sortBy)) {
            result.sort(Comparator.comparingDouble(Transaction::getAmount));
        } else {
            result.sort(Comparator.comparing(Transaction::getDate).reversed()
                    .thenComparing(Transaction::getCreatedAt).reversed());
        }
        return result;
    }

    public double getTotalIncome() {
        return transactions.stream()
                .filter(t -> t.getType() == TransactionType.INCOME)
                .mapToDouble(Transaction::getAmount)
                .sum();
    }

    public double getTotalExpenses() {
        return transactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .mapToDouble(Transaction::getAmount)
                .sum();
    }

    public double getAvailableBalance() {
        return getTotalIncome() - getTotalExpenses();
    }

    public double getExpensesForMonth(YearMonth month) {
        return transactions.stream()
                .filter(t -> t.getType() == TransactionType.EXPENSE)
                .filter(t -> YearMonth.from(t.getDate()).equals(month))
                .mapToDouble(Transaction::getAmount)
                .sum();
    }

    public double getIncomeForMonth(YearMonth month) {
        return transactions.stream()
                .filter(t -> t.getType() == TransactionType.INCOME)
                .filter(t -> YearMonth.from(t.getDate()).equals(month))
                .mapToDouble(Transaction::getAmount)
                .sum();
    }

    public Map<String, Double> getExpenseByCategory() {
        Map<String, Double> totals = new LinkedHashMap<>();
        for (Transaction t : transactions) {
            if (t.getType() == TransactionType.EXPENSE) {
                totals.merge(t.getCategory(), t.getAmount(), Double::sum);
            }
        }
        return totals;
    }

    public Map<String, Double> getExpenseByCategoryForMonth(YearMonth month) {
        Map<String, Double> totals = new LinkedHashMap<>();
        for (Transaction t : transactions) {
            if (t.getType() == TransactionType.EXPENSE && YearMonth.from(t.getDate()).equals(month)) {
                totals.merge(t.getCategory(), t.getAmount(), Double::sum);
            }
        }
        return totals;
    }

    public Map<YearMonth, double[]> getMonthlyIncomeAndExpenses(int maxMonths) {
        TreeMap<YearMonth, double[]> map = new TreeMap<>();
        for (Transaction t : transactions) {
            YearMonth ym = YearMonth.from(t.getDate());
            double[] pair = map.computeIfAbsent(ym, k -> new double[2]);
            if (t.getType() == TransactionType.INCOME) {
                pair[0] += t.getAmount();
            } else {
                pair[1] += t.getAmount();
            }
        }
        while (map.size() > maxMonths) {
            map.pollFirstEntry();
        }
        return map;
    }

    public Map<LocalDate, Double> getDailyExpenseSummary() {
        TreeMap<LocalDate, Double> map = new TreeMap<>(Comparator.reverseOrder());
        for (Transaction t : transactions) {
            if (t.getType() == TransactionType.EXPENSE) {
                map.merge(t.getDate(), t.getAmount(), Double::sum);
            }
        }
        return map;
    }

    public Map<String, Double> getWeeklyExpenseSummary() {
        TreeMap<String, Double> map = new TreeMap<>(Comparator.reverseOrder());
        WeekFields wf = WeekFields.ISO;
        for (Transaction t : transactions) {
            if (t.getType() == TransactionType.EXPENSE) {
                int year = t.getDate().get(wf.weekBasedYear());
                int week = t.getDate().get(wf.weekOfWeekBasedYear());
                String key = String.format("%d-W%02d", year, week);
                map.merge(key, t.getAmount(), Double::sum);
            }
        }
        return map;
    }

    public Map<YearMonth, Double> getMonthlyExpenseSummary() {
        TreeMap<YearMonth, Double> map = new TreeMap<>(Comparator.reverseOrder());
        for (Transaction t : transactions) {
            if (t.getType() == TransactionType.EXPENSE) {
                map.merge(YearMonth.from(t.getDate()), t.getAmount(), Double::sum);
            }
        }
        return map;
    }

    public int countByCategory(String categoryName) {
        int count = 0;
        for (Transaction t : transactions) {
            if (t.getCategory().equalsIgnoreCase(categoryName)) {
                count++;
            }
        }
        return count;
    }

    public void renameCategoryInTransactions(String oldName, String newName) {
        boolean changed = false;
        for (Transaction t : transactions) {
            if (t.getCategory().equalsIgnoreCase(oldName)) {
                t.setCategory(newName);
                changed = true;
            }
        }
        if (changed) {
            save();
            notifyListeners();
        }
    }

    private LocalDate parseDate(String raw) {
        try {
            return LocalDate.parse(raw);
        } catch (Exception e) {
            return LocalDate.now();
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
