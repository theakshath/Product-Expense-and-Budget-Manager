package com.expensemanager.model;

import com.expensemanager.model.Transaction.TransactionType;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Represents a recurring income or expense schedule (Daily, Weekly, or Monthly).
 */
public class RecurringTransaction extends FinancialRecord {
    public enum Frequency {
        DAILY("Daily"),
        WEEKLY("Weekly"),
        MONTHLY("Monthly");

        private final String displayName;

        Frequency(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        public static Frequency fromString(String raw) {
            if (raw == null) {
                return MONTHLY;
            }
            for (Frequency f : values()) {
                if (f.name().equalsIgnoreCase(raw.trim()) || f.displayName.equalsIgnoreCase(raw.trim())) {
                    return f;
                }
            }
            return MONTHLY;
        }
    }

    private TransactionType type;
    private String category;
    private String paymentMethod;
    private String description;
    private Frequency frequency;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean active;
    private LocalDate lastGeneratedDate;

    public RecurringTransaction(TransactionType type, String category, String paymentMethod,
                                double amount, String description, Frequency frequency,
                                LocalDate startDate, LocalDate endDate, boolean active) {
        super(amount);
        this.type = (type == null) ? TransactionType.EXPENSE : type;
        this.category = (category == null || category.isBlank()) ? "Others" : category.trim();
        this.paymentMethod = (paymentMethod == null || paymentMethod.isBlank()) ? "Bank Transfer" : paymentMethod.trim();
        this.description = (description == null) ? "" : description.trim();
        this.frequency = (frequency == null) ? Frequency.MONTHLY : frequency;
        this.startDate = (startDate == null) ? LocalDate.now() : startDate;
        this.endDate = endDate;
        this.active = active;
        this.lastGeneratedDate = null;
    }

    public RecurringTransaction(String id, TransactionType type, String category, String paymentMethod,
                                double amount, String description, Frequency frequency,
                                LocalDate startDate, LocalDate endDate, boolean active,
                                LocalDate lastGeneratedDate, LocalDateTime createdAt) {
        super(id, amount, createdAt);
        this.type = (type == null) ? TransactionType.EXPENSE : type;
        this.category = (category == null || category.isBlank()) ? "Others" : category.trim();
        this.paymentMethod = (paymentMethod == null || paymentMethod.isBlank()) ? "Bank Transfer" : paymentMethod.trim();
        this.description = (description == null) ? "" : description.trim();
        this.frequency = (frequency == null) ? Frequency.MONTHLY : frequency;
        this.startDate = (startDate == null) ? LocalDate.now() : startDate;
        this.endDate = endDate;
        this.active = active;
        this.lastGeneratedDate = lastGeneratedDate;
    }

    public TransactionType getType() { return type; }
    public void setType(TransactionType type) { this.type = type; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Frequency getFrequency() { return frequency; }
    public void setFrequency(Frequency frequency) { this.frequency = frequency; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public LocalDate getLastGeneratedDate() { return lastGeneratedDate; }
    public void setLastGeneratedDate(LocalDate lastGeneratedDate) { this.lastGeneratedDate = lastGeneratedDate; }

    public LocalDate getNextDueDate() {
        if (lastGeneratedDate == null) {
            return startDate;
        }
        return switch (frequency) {
            case DAILY -> lastGeneratedDate.plusDays(1);
            case WEEKLY -> lastGeneratedDate.plusWeeks(1);
            case MONTHLY -> lastGeneratedDate.plusMonths(1);
        };
    }

    @Override
    public String getRecordType() {
        return "Recurring " + type.getDisplayName();
    }

    @Override
    public String getSummary() {
        return String.format("%s (%s) - %.2f [%s]", description, frequency.getDisplayName(), getAmount(),
                active ? "Active" : "Inactive");
    }
}
