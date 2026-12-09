package com.expensemanager.manager;

import com.expensemanager.model.RecurringTransaction;
import com.expensemanager.model.RecurringTransaction.Frequency;
import com.expensemanager.model.Transaction;
import com.expensemanager.model.Transaction.TransactionType;
import com.expensemanager.storage.JsonStorage;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages recurring transactions (Daily, Weekly, Monthly) with strict duplicate prevention.
 */
public class RecurringTransactionManager {
    private static final String FILE_NAME = "recurring_transactions.json";
    private final List<RecurringTransaction> items = new ArrayList<>();
    private final List<DataChangeListener> listeners = new ArrayList<>();

    public RecurringTransactionManager() {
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
        items.clear();
        List<Map<String, Object>> rows = JsonStorage.loadObjectList(FILE_NAME);
        for (Map<String, Object> row : rows) {
            String id = JsonStorage.asString(row.get("id"), "");
            TransactionType type = TransactionType.fromString(JsonStorage.asString(row.get("type"), "EXPENSE"));
            String category = JsonStorage.asString(row.get("category"), "Others");
            String paymentMethod = JsonStorage.asString(row.get("paymentMethod"), "Bank Transfer");
            double amount = JsonStorage.asDouble(row.get("amount"), 0.0);
            String description = JsonStorage.asString(row.get("description"), "");
            Frequency freq = Frequency.fromString(JsonStorage.asString(row.get("frequency"), "MONTHLY"));
            LocalDate start = parseDate(JsonStorage.asString(row.get("startDate"), LocalDate.now().toString()), LocalDate.now());
            LocalDate end = parseDate(JsonStorage.asString(row.get("endDate"), null), null);
            boolean active = JsonStorage.asBoolean(row.get("active"), true);
            LocalDate lastGen = parseDate(JsonStorage.asString(row.get("lastGeneratedDate"), null), null);
            LocalDateTime createdAt = parseDateTime(JsonStorage.asString(row.get("createdAt"), null));
            items.add(new RecurringTransaction(id, type, category, paymentMethod, amount, description,
                    freq, start, end, active, lastGen, createdAt));
        }
    }

    public void save() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (RecurringTransaction r : items) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", r.getId());
            map.put("type", r.getType().name());
            map.put("category", r.getCategory());
            map.put("paymentMethod", r.getPaymentMethod());
            map.put("amount", r.getAmount());
            map.put("description", r.getDescription());
            map.put("frequency", r.getFrequency().name());
            map.put("startDate", r.getStartDate().toString());
            map.put("endDate", r.getEndDate() != null ? r.getEndDate().toString() : null);
            map.put("active", r.isActive());
            map.put("lastGeneratedDate", r.getLastGeneratedDate() != null ? r.getLastGeneratedDate().toString() : null);
            map.put("createdAt", r.getCreatedAt().toString());
            rows.add(map);
        }
        try {
            JsonStorage.saveObjectList(FILE_NAME, rows);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save recurring transactions: " + e.getMessage(), e);
        }
    }

    public void addRecurring(RecurringTransaction rt) {
        if (rt == null || rt.getAmount() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        if (rt.getDescription().isBlank()) {
            throw new IllegalArgumentException("Description cannot be empty.");
        }
        items.add(rt);
        save();
        notifyListeners();
    }

    public boolean updateRecurring(RecurringTransaction updated) {
        if (updated == null || updated.getAmount() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(updated.getId())) {
                items.set(i, updated);
                save();
                notifyListeners();
                return true;
            }
        }
        return false;
    }

    public boolean toggleActive(String id) {
        for (RecurringTransaction r : items) {
            if (r.getId().equals(id)) {
                r.setActive(!r.isActive());
                save();
                notifyListeners();
                return true;
            }
        }
        return false;
    }

    public boolean deleteRecurring(String id) {
        boolean removed = items.removeIf(r -> r.getId().equals(id));
        if (removed) {
            save();
            notifyListeners();
        }
        return removed;
    }

    /**
     * Generates due transactions up to today without creating duplicates on restarts.
     * Tracks lastGeneratedDate and checks existing transactions for same date+description+category+amount.
     */
    public int processDueTransactions(TransactionManager transactionManager) {
        LocalDate today = LocalDate.now();
        int generatedCount = 0;
        boolean changed = false;

        for (RecurringTransaction r : items) {
            if (!r.isActive()) {
                continue;
            }
            LocalDate nextDue = r.getNextDueDate();
            while (!nextDue.isAfter(today)) {
                if (r.getEndDate() != null && nextDue.isAfter(r.getEndDate())) {
                    r.setActive(false);
                    changed = true;
                    break;
                }
                if (!alreadyExists(transactionManager, nextDue, r)) {
                    Transaction tx = new Transaction(
                            nextDue,
                            r.getType(),
                            r.getCategory(),
                            r.getPaymentMethod(),
                            r.getAmount(),
                            r.getDescription() + " [Recurring]"
                    );
                    transactionManager.addTransaction(tx);
                    generatedCount++;
                }
                r.setLastGeneratedDate(nextDue);
                changed = true;
                nextDue = r.getNextDueDate();
            }
        }
        if (changed) {
            save();
            notifyListeners();
        }
        return generatedCount;
    }

    private boolean alreadyExists(TransactionManager tm, LocalDate date, RecurringTransaction r) {
        String expectedDesc = r.getDescription() + " [Recurring]";
        for (Transaction t : tm.getAllTransactions()) {
            if (t.getDate().equals(date)
                    && t.getType() == r.getType()
                    && t.getCategory().equalsIgnoreCase(r.getCategory())
                    && Math.abs(t.getAmount() - r.getAmount()) < 0.001
                    && t.getDescription().equalsIgnoreCase(expectedDesc)) {
                return true;
            }
        }
        return false;
    }

    public List<RecurringTransaction> getAll() {
        return new ArrayList<>(items);
    }

    private LocalDate parseDate(String raw, LocalDate fallback) {
        if (raw == null || raw.isBlank() || "null".equals(raw)) {
            return fallback;
        }
        try {
            return LocalDate.parse(raw);
        } catch (Exception e) {
            return fallback;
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
