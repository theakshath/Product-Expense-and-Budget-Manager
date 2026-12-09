package com.expensemanager.manager;

import com.expensemanager.model.Category;
import com.expensemanager.storage.JsonStorage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages expense and income categories and persists them to categories.json.
 */
public class CategoryManager {
    private static final String FILE_NAME = "categories.json";
    private final List<Category> categories = new ArrayList<>();
    private final List<DataChangeListener> listeners = new ArrayList<>();

    public CategoryManager() {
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
        categories.clear();
        List<Map<String, Object>> rows = JsonStorage.loadObjectList(FILE_NAME);
        for (Map<String, Object> row : rows) {
            String id = JsonStorage.asString(row.get("id"), "");
            String name = JsonStorage.asString(row.get("name"), "Others");
            String type = JsonStorage.asString(row.get("type"), "EXPENSE");
            String colorHex = JsonStorage.asString(row.get("colorHex"), "#64748B");
            boolean isDefault = JsonStorage.asBoolean(row.get("defaultCategory"), false);
            categories.add(new Category(id, name, type, colorHex, isDefault));
        }
        if (categories.isEmpty()) {
            seedDefaults();
            save();
        }
    }

    private void seedDefaults() {
        categories.add(new Category("Food", "EXPENSE", "#F97316", true));
        categories.add(new Category("Travel", "EXPENSE", "#3B82F6", true));
        categories.add(new Category("Shopping", "EXPENSE", "#EC4899", true));
        categories.add(new Category("Education", "EXPENSE", "#8B5CF6", true));
        categories.add(new Category("Entertainment", "EXPENSE", "#EAB308", true));
        categories.add(new Category("Bills", "EXPENSE", "#EF4444", true));
        categories.add(new Category("Healthcare", "EXPENSE", "#10B981", true));
        categories.add(new Category("Others", "BOTH", "#64748B", true));

        categories.add(new Category("Salary", "INCOME", "#059669", true));
        categories.add(new Category("Freelance", "INCOME", "#0EA5E9", true));
        categories.add(new Category("Investment", "INCOME", "#6366F1", true));
        categories.add(new Category("Gift", "INCOME", "#14B8A6", true));
    }

    public void save() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Category c : categories) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", c.getId());
            map.put("name", c.getName());
            map.put("type", c.getType());
            map.put("colorHex", c.getColorHex());
            map.put("defaultCategory", c.isDefaultCategory());
            rows.add(map);
        }
        try {
            JsonStorage.saveObjectList(FILE_NAME, rows);
        } catch (IOException e) {
            throw new RuntimeException("Failed to save categories: " + e.getMessage(), e);
        }
    }

    public List<Category> getAllCategories() {
        return new ArrayList<>(categories);
    }

    public List<Category> getCategoriesForType(String type) {
        List<Category> filtered = new ArrayList<>();
        for (Category c : categories) {
            if ("BOTH".equalsIgnoreCase(c.getType()) || c.getType().equalsIgnoreCase(type)) {
                filtered.add(c);
            }
        }
        return filtered;
    }

    public List<String> getCategoryNamesForType(String type) {
        List<String> names = new ArrayList<>();
        for (Category c : getCategoriesForType(type)) {
            names.add(c.getName());
        }
        return names;
    }

    public Category findByName(String name) {
        if (name == null) {
            return null;
        }
        for (Category c : categories) {
            if (c.getName().equalsIgnoreCase(name.trim())) {
                return c;
            }
        }
        return null;
    }

    public String getColorHex(String categoryName) {
        Category c = findByName(categoryName);
        return c != null ? c.getColorHex() : "#64748B";
    }

    public boolean addCategory(String name, String type, String colorHex) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Category name cannot be empty.");
        }
        if (findByName(name) != null) {
            return false;
        }
        categories.add(new Category(name.trim(), type, colorHex, false));
        save();
        notifyListeners();
        return true;
    }

    public boolean updateCategory(String id, String newName, String newType, String newColorHex) {
        if (newName == null || newName.isBlank()) {
            throw new IllegalArgumentException("Category name cannot be empty.");
        }
        for (Category c : categories) {
            if (c.getId().equals(id)) {
                Category existingWithName = findByName(newName);
                if (existingWithName != null && !existingWithName.getId().equals(id)) {
                    return false;
                }
                c.setName(newName.trim());
                c.setType(newType);
                c.setColorHex(newColorHex);
                save();
                notifyListeners();
                return true;
            }
        }
        return false;
    }

    public boolean deleteCategory(String id) {
        boolean removed = categories.removeIf(c -> c.getId().equals(id));
        if (removed) {
            save();
            notifyListeners();
        }
        return removed;
    }
}
