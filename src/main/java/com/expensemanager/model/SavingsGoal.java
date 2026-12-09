package com.expensemanager.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Represents a personal savings goal with target amount, current saved amount, and target date.
 */
public class SavingsGoal extends FinancialRecord {
    private String name;
    private double currentAmount;
    private LocalDate targetDate;

    public SavingsGoal(String name, double targetAmount, double currentAmount, LocalDate targetDate) {
        super(targetAmount);
        this.name = (name == null || name.isBlank()) ? "Savings Goal" : name.trim();
        this.currentAmount = Math.max(0.0, currentAmount);
        this.targetDate = targetDate;
    }

    public SavingsGoal(String id, String name, double targetAmount, double currentAmount,
                       LocalDate targetDate, LocalDateTime createdAt) {
        super(id, targetAmount, createdAt);
        this.name = (name == null || name.isBlank()) ? "Savings Goal" : name.trim();
        this.currentAmount = Math.max(0.0, currentAmount);
        this.targetDate = targetDate;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = (name == null || name.isBlank()) ? "Savings Goal" : name.trim();
    }

    public double getTargetAmount() {
        return getAmount();
    }

    public void setTargetAmount(double targetAmount) {
        setAmount(targetAmount);
    }

    public double getCurrentAmount() {
        return currentAmount;
    }

    public void setCurrentAmount(double currentAmount) {
        this.currentAmount = Math.max(0.0, currentAmount);
    }

    public LocalDate getTargetDate() {
        return targetDate;
    }

    public void setTargetDate(LocalDate targetDate) {
        this.targetDate = targetDate;
    }

    public double getRemainingAmount() {
        return Math.max(0.0, getTargetAmount() - currentAmount);
    }

    public double getCompletionPercentage() {
        if (getTargetAmount() <= 0) {
            return 0.0;
        }
        return (currentAmount / getTargetAmount()) * 100.0;
    }

    @Override
    public String getRecordType() {
        return "Savings Goal";
    }

    @Override
    public String getSummary() {
        return String.format("%s: %.2f / %.2f (%.1f%%)", name, currentAmount, getTargetAmount(), getCompletionPercentage());
    }
}
