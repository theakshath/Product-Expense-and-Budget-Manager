package com.expensemanager.manager;

import com.expensemanager.model.BillReminder;
import com.expensemanager.storage.JsonStorage;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages bill reminders, due/reminder dates, and paid status in bill_reminders.json.
 */
public class BillReminderManager {
    private static final String FILE_NAME = "bill_reminders.json";
    private final List<BillReminder> bills = new ArrayList<>();
    private final List<DataChangeListener> listeners = new ArrayList<>();

    public BillReminderManager() {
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
        bills.clear();
        List<Map<String, Object>> rows = JsonStorage.loadObjectList(FILE_NAME);
        for (Map<String, Object> row : rows) {
            String id = JsonStorage.asString(row.get("id"), "");
            String title = JsonStorage.asString(row.get("title"), "Bill");
            String category = JsonStorage.asString(row.get("category"), "Bills");
            double amount = JsonStorage.asDouble(row.get("amount"), 0.0);
            LocalDate due = parseDate(JsonStorage.asString(row.get("dueDate"), LocalDate.now().toString()), LocalDate.now());
            LocalDate rem = parseDate(JsonStorage.asString(row.get("reminderDate"), due.minusDays(2).toString()), due.minusDays(2));
            boolean paid = JsonStorage.asBoolean(row.get("paid"), false);
            LocalDate paidDate = parseDate(JsonStorage.asString(row.get("paidDate"), null), null);
            LocalDateTime createdAt = parseDateTime(JsonStorage.asString(row.get("createdAt"), null));
            bills.add(new BillReminder(id, title, category, amount, due, rem, paid, paidDate, createdAt));
        }
    }

    public void save() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (BillReminder b : bills) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", b.getId());
            map.put("title", b.getTitle());
            map.put("category", b.getCategory());
            map.put("amount", b.getAmount());
            map.put("dueDate", b.getDueDate().toString());
            map.put("reminderDate", b.getReminderDate().toString());
            map.put("paid", b.isPaid());
            map.put("paidDate", b.getPaidDate() != null ? b.getPaidDate().toString() : null);
            map.put("createdAt", b.getCreatedAt().toString());
            rows.add(map);
        }
        try {
            JsonStorage.saveObjectList(FILE_NAME, rows);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save bill reminders: " + e.getMessage(), e);
        }
    }

    public void addBill(BillReminder bill) {
        if (bill == null || bill.getTitle().isBlank()) {
            throw new IllegalArgumentException("Bill title cannot be empty.");
        }
        if (bill.getAmount() <= 0) {
            throw new IllegalArgumentException("Bill amount must be greater than zero.");
        }
        bills.add(bill);
        save();
        notifyListeners();
    }

    public boolean markAsPaid(String id) {
        for (BillReminder b : bills) {
            if (b.getId().equals(id)) {
                b.setPaid(true);
                b.setPaidDate(LocalDate.now());
                save();
                notifyListeners();
                return true;
            }
        }
        return false;
    }

    public boolean deleteBill(String id) {
        boolean removed = bills.removeIf(b -> b.getId().equals(id));
        if (removed) {
            save();
            notifyListeners();
        }
        return removed;
    }

    public List<BillReminder> getAllBills() {
        List<BillReminder> copy = new ArrayList<>(bills);
        copy.sort(Comparator.comparing(BillReminder::isPaid).thenComparing(BillReminder::getDueDate));
        return copy;
    }

    public List<BillReminder> getPendingBills() {
        List<BillReminder> pending = new ArrayList<>();
        for (BillReminder b : getAllBills()) {
            if (!b.isPaid()) {
                pending.add(b);
            }
        }
        return pending;
    }

    public List<BillReminder> getUpcomingBills(int withinDays) {
        LocalDate cutoff = LocalDate.now().plusDays(withinDays);
        List<BillReminder> upcoming = new ArrayList<>();
        for (BillReminder b : getPendingBills()) {
            if (!b.getDueDate().isAfter(cutoff)) {
                upcoming.add(b);
            }
        }
        return upcoming;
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
