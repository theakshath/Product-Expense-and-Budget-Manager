package com.expensemanager.model;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Abstract base class representing a financial record in the application.
 * Demonstrates Abstraction and Inheritance for Transaction and Budget models.
 */
public abstract class FinancialRecord {
    private String id;
    private double amount;
    private LocalDateTime createdAt;

    public FinancialRecord() {
        this.id = UUID.randomUUID().toString();
        this.createdAt = LocalDateTime.now();
    }

    public FinancialRecord(double amount) {
        this();
        this.amount = amount;
    }

    public FinancialRecord(String id, double amount, LocalDateTime createdAt) {
        this.id = (id == null || id.isBlank()) ? UUID.randomUUID().toString() : id;
        this.amount = amount;
        this.createdAt = (createdAt == null) ? LocalDateTime.now() : createdAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount cannot be negative.");
        }
        this.amount = amount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Returns the type label of this financial record.
     */
    public abstract String getRecordType();

    /**
     * Returns a concise human-readable summary of this record.
     */
    public abstract String getSummary();
}
