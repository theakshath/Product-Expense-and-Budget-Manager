package com.expensemanager.model;

import java.time.LocalDateTime;
import java.time.YearMonth;

/**
 * Represents a monthly spending budget for a specific expense category.
 */
public class Budget extends FinancialRecord {
    private String category;
    private YearMonth month;

    public Budget() {
        super();
        this.category = "Others";
        this.month = YearMonth.now();
    }

    public Budget(String category, double limitAmount) {
        this(category, YearMonth.now(), limitAmount);
    }

    public Budget(String category, YearMonth month, double limitAmount) {
        super(limitAmount);
        this.category = (category == null || category.isBlank()) ? "Others" : category.trim();
        this.month = (month == null) ? YearMonth.now() : month;
    }

    public Budget(String id, String category, YearMonth month, double limitAmount, LocalDateTime createdAt) {
        super(id, limitAmount, createdAt);
        this.category = (category == null || category.isBlank()) ? "Others" : category.trim();
        this.month = (month == null) ? YearMonth.now() : month;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = (category == null || category.isBlank()) ? "Others" : category.trim();
    }

    public YearMonth getMonth() {
        return month;
    }

    public void setMonth(YearMonth month) {
        this.month = (month == null) ? YearMonth.now() : month;
    }

    public double getLimitAmount() {
        return getAmount();
    }

    public void setLimitAmount(double limitAmount) {
        setAmount(limitAmount);
    }

    @Override
    public String getRecordType() {
        return "Budget";
    }

    @Override
    public String getSummary() {
        return String.format("%s (%s): %.2f", category, month, getAmount());
    }
}
