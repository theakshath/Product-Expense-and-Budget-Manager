package com.expensemanager.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Represents a bill reminder with due date, reminder date, and paid status.
 */
public class BillReminder extends FinancialRecord {
    private String title;
    private String category;
    private LocalDate dueDate;
    private LocalDate reminderDate;
    private boolean paid;
    private LocalDate paidDate;

    public BillReminder(String title, String category, double amount, LocalDate dueDate, LocalDate reminderDate) {
        super(amount);
        this.title = (title == null || title.isBlank()) ? "Bill" : title.trim();
        this.category = (category == null || category.isBlank()) ? "Bills" : category.trim();
        this.dueDate = (dueDate == null) ? LocalDate.now() : dueDate;
        this.reminderDate = (reminderDate == null) ? this.dueDate.minusDays(2) : reminderDate;
        this.paid = false;
        this.paidDate = null;
    }

    public BillReminder(String id, String title, String category, double amount, LocalDate dueDate,
                        LocalDate reminderDate, boolean paid, LocalDate paidDate, LocalDateTime createdAt) {
        super(id, amount, createdAt);
        this.title = (title == null || title.isBlank()) ? "Bill" : title.trim();
        this.category = (category == null || category.isBlank()) ? "Bills" : category.trim();
        this.dueDate = (dueDate == null) ? LocalDate.now() : dueDate;
        this.reminderDate = (reminderDate == null) ? this.dueDate.minusDays(2) : reminderDate;
        this.paid = paid;
        this.paidDate = paidDate;
    }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public LocalDate getReminderDate() { return reminderDate; }
    public void setReminderDate(LocalDate reminderDate) { this.reminderDate = reminderDate; }
    public boolean isPaid() { return paid; }
    public void setPaid(boolean paid) { this.paid = paid; }
    public LocalDate getPaidDate() { return paidDate; }
    public void setPaidDate(LocalDate paidDate) { this.paidDate = paidDate; }

    public boolean isOverdue() {
        return !paid && dueDate.isBefore(LocalDate.now());
    }

    @Override
    public String getRecordType() {
        return "Bill Reminder";
    }

    @Override
    public String getSummary() {
        return String.format("%s - %.2f (Due %s) [%s]", title, getAmount(), dueDate, paid ? "Paid" : "Pending");
    }
}
