package com.expensemanager.manager;

import com.expensemanager.model.SavingsGoal;
import com.expensemanager.storage.JsonStorage;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages personal savings goals, contributions, and JSON persistence in savings_goals.json.
 */
public class SavingsGoalManager {
    private static final String FILE_NAME = "savings_goals.json";
    private final List<SavingsGoal> goals = new ArrayList<>();
    private final List<DataChangeListener> listeners = new ArrayList<>();

    public SavingsGoalManager() {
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
        goals.clear();
        List<Map<String, Object>> rows = JsonStorage.loadObjectList(FILE_NAME);
        for (Map<String, Object> row : rows) {
            String id = JsonStorage.asString(row.get("id"), "");
            String name = JsonStorage.asString(row.get("name"), "Goal");
            double target = JsonStorage.asDouble(row.get("targetAmount"), 0.0);
            double current = JsonStorage.asDouble(row.get("currentAmount"), 0.0);
            LocalDate targetDate = parseDate(JsonStorage.asString(row.get("targetDate"), null));
            LocalDateTime createdAt = parseDateTime(JsonStorage.asString(row.get("createdAt"), null));
            goals.add(new SavingsGoal(id, name, target, current, targetDate, createdAt));
        }
    }

    public void save() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (SavingsGoal g : goals) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", g.getId());
            map.put("name", g.getName());
            map.put("targetAmount", g.getTargetAmount());
            map.put("currentAmount", g.getCurrentAmount());
            map.put("targetDate", g.getTargetDate() != null ? g.getTargetDate().toString() : null);
            map.put("createdAt", g.getCreatedAt().toString());
            rows.add(map);
        }
        try {
            JsonStorage.saveObjectList(FILE_NAME, rows);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save savings goals: " + e.getMessage(), e);
        }
    }

    public void addGoal(SavingsGoal goal) {
        if (goal == null || goal.getName().isBlank()) {
            throw new IllegalArgumentException("Goal name cannot be empty.");
        }
        if (goal.getTargetAmount() <= 0) {
            throw new IllegalArgumentException("Target amount must be greater than zero.");
        }
        goals.add(goal);
        save();
        notifyListeners();
    }

    public boolean addContribution(String goalId, double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Contribution amount must be greater than zero.");
        }
        for (SavingsGoal g : goals) {
            if (g.getId().equals(goalId)) {
                g.setCurrentAmount(g.getCurrentAmount() + amount);
                save();
                notifyListeners();
                return true;
            }
        }
        return false;
    }

    public boolean updateGoal(String id, String name, double targetAmount, double currentAmount, LocalDate targetDate) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Goal name cannot be empty.");
        }
        if (targetAmount <= 0) {
            throw new IllegalArgumentException("Target amount must be greater than zero.");
        }
        for (SavingsGoal g : goals) {
            if (g.getId().equals(id)) {
                g.setName(name);
                g.setTargetAmount(targetAmount);
                g.setCurrentAmount(currentAmount);
                g.setTargetDate(targetDate);
                save();
                notifyListeners();
                return true;
            }
        }
        return false;
    }

    public boolean deleteGoal(String id) {
        boolean removed = goals.removeIf(g -> g.getId().equals(id));
        if (removed) {
            save();
            notifyListeners();
        }
        return removed;
    }

    public List<SavingsGoal> getAllGoals() {
        return new ArrayList<>(goals);
    }

    private LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank() || "null".equals(raw)) {
            return null;
        }
        try {
            return LocalDate.parse(raw);
        } catch (Exception e) {
            return null;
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
