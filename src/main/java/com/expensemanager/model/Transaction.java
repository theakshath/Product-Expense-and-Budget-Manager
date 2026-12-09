package com.expensemanager.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Represents a personal income or expense transaction.
 */
public class Transaction extends FinancialRecord {

    public enum TransactionType {
        INCOME("Income"),
        EXPENSE("Expense");

        private final String displayName;

        TransactionType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        public static TransactionType fromString(String value) {
            if (value == null) {
                return EXPENSE;
            }
            for (TransactionType type : values()) {
                if (type.name().equalsIgnoreCase(value.trim())
                        || type.displayName.equalsIgnoreCase(value.trim())) {
                    return type;
                }
            }
            return EXPENSE;
        }
    }

    private LocalDate date;
    private TransactionType type;
    private String category;
    private String paymentMethod;
    private String description;

    public Transaction() {
        super();
        this.date = LocalDate.now();
        this.type = TransactionType.EXPENSE;
        this.category = "Others";
        this.paymentMethod = "Cash";
        this.description = "";
    }

    public Transaction(LocalDate date, TransactionType type, String category, double amount, String description) {
        this(date, type, category, "Cash", amount, description);
    }

    public Transaction(LocalDate date, TransactionType type, String category, String paymentMethod,
                       double amount, String description) {
        super(amount);
        this.date = (date == null) ? LocalDate.now() : date;
        this.type = (type == null) ? TransactionType.EXPENSE : type;
        this.category = (category == null || category.isBlank()) ? "Others" : category.trim();
        this.paymentMethod = (paymentMethod == null || paymentMethod.isBlank()) ? "Cash" : paymentMethod.trim();
        this.description = (description == null) ? "" : description.trim();
    }

    public Transaction(String id, LocalDate date, TransactionType type, String category,
                       double amount, String description, LocalDateTime createdAt) {
        this(id, date, type, category, "Cash", amount, description, createdAt);
    }

    public Transaction(String id, LocalDate date, TransactionType type, String category, String paymentMethod,
                       double amount, String description, LocalDateTime createdAt) {
        super(id, amount, createdAt);
        this.date = (date == null) ? LocalDate.now() : date;
        this.type = (type == null) ? TransactionType.EXPENSE : type;
        this.category = (category == null || category.isBlank()) ? "Others" : category.trim();
        this.paymentMethod = (paymentMethod == null || paymentMethod.isBlank()) ? "Cash" : paymentMethod.trim();
        this.description = (description == null) ? "" : description.trim();
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = (paymentMethod == null || paymentMethod.isBlank()) ? "Cash" : paymentMethod.trim();
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public TransactionType getType() {
        return type;
    }

    public void setType(TransactionType type) {
        this.type = type;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = (category == null || category.isBlank()) ? "Others" : category.trim();
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = (description == null) ? "" : description.trim();
    }

    @Override
    public String getRecordType() {
        return type.getDisplayName();
    }

    @Override
    public String getSummary() {
        return getSummary(true);
    }

    /**
     * Overloaded summary method allowing optional date inclusion.
     */
    public String getSummary(boolean includeDate) {
        if (includeDate) {
            return String.format("%s | %s | %s | %.2f", date, type.getDisplayName(), category, getAmount());
        }
        return String.format("%s (%s): %.2f", description, category, getAmount());
    }
}
