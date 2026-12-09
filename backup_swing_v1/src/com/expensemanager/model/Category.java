package com.expensemanager.model;

import java.util.UUID;

/**
 * Represents a transaction category with color metadata.
 */
public class Category {
    private String id;
    private String name;
    private String type; // "EXPENSE", "INCOME", or "BOTH"
    private String colorHex;
    private boolean defaultCategory;

    public Category() {
        this.id = UUID.randomUUID().toString();
        this.name = "Others";
        this.type = "EXPENSE";
        this.colorHex = "#64748B";
        this.defaultCategory = false;
    }

    public Category(String name, String type, String colorHex, boolean defaultCategory) {
        this(UUID.randomUUID().toString(), name, type, colorHex, defaultCategory);
    }

    public Category(String id, String name, String type, String colorHex, boolean defaultCategory) {
        this.id = (id == null || id.isBlank()) ? UUID.randomUUID().toString() : id;
        this.name = (name == null || name.isBlank()) ? "Others" : name.trim();
        this.type = (type == null || type.isBlank()) ? "EXPENSE" : type.trim().toUpperCase();
        this.colorHex = (colorHex == null || colorHex.isBlank()) ? "#64748B" : colorHex.trim();
        this.defaultCategory = defaultCategory;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = (name == null || name.isBlank()) ? "Others" : name.trim();
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = (type == null || type.isBlank()) ? "EXPENSE" : type.trim().toUpperCase();
    }

    public String getColorHex() {
        return colorHex;
    }

    public void setColorHex(String colorHex) {
        this.colorHex = (colorHex == null || colorHex.isBlank()) ? "#64748B" : colorHex.trim();
    }

    public boolean isDefaultCategory() {
        return defaultCategory;
    }

    public void setDefaultCategory(boolean defaultCategory) {
        this.defaultCategory = defaultCategory;
    }

    @Override
    public String toString() {
        return name;
    }
}
